package com.silas.screenrecorder.recording

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AudioEffect
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.media.projection.MediaProjection
import android.os.Build
import android.util.Log
import kotlin.math.log10
import kotlin.math.sqrt

/** The [AudioRecord] with the ring that absorbs its jitter, the [gain] it is played with and its effects. */
internal class AudioSource(
    val record: AudioRecord,
    val gain: Float,
    private val effects: List<AudioEffect> = emptyList(),
) {
    val ring = PcmRing(AudioCapture.RING_BYTES)

    fun release() {
        for (effect in effects) runCatching { effect.release() }
        runCatching { record.release() }
    }
}

/** Fixed size queue of PCM bytes that forgets the oldest bytes when it overflows. */
internal class PcmRing(private val capacity: Int) {
    private val data = ByteArray(capacity)
    private var head = 0
    var size = 0
        private set

    fun write(
        source: ByteArray,
        length: Int,
    ) {
        val kept = minOf(length, capacity)
        val skipped = length - kept
        val overflow = size + kept - capacity
        if (overflow > 0) drop(overflow)
        var tail = (head + size) % capacity
        for (index in skipped until length) {
            data[tail] = source[index]
            tail = (tail + 1) % capacity
        }
        size += kept
    }

    /** Moves up to [length] of the oldest bytes into [target] and returns how many it moved. */
    fun read(
        target: ByteArray,
        length: Int,
    ): Int {
        val count = minOf(length, size)
        for (index in 0 until count) target[index] = data[(head + index) % capacity]
        drop(count)
        return count
    }

    fun clear() = drop(size)

    private fun drop(count: Int) {
        head = (head + count) % capacity
        size -= count
    }
}

/**
 * The microphone or the sound the device plays, encoded to AAC.
 *
 * A dedicated thread reads the source into its ring and, every [FRAME_SAMPLES] of clock time, takes exactly one
 * frame out of it into one encoder input. Counting the timestamps (see [AudioTimeline]) is what keeps the
 * sound smooth, and doing it off the video thread keeps the video smooth.
 */
internal class AudioCapture private constructor(
    private val mic: AudioSource?,
    private val device: AudioSource?,
    val codec: MediaCodec,
    private val dump: AecDump?,
    /** Time the first frame is anchored to; it must not include paused time. */
    private val clockMicros: () -> Long,
) {
    /** The device first: its echo reaches the microphone, never the other way around. */
    private val sources = listOfNotNull(device, mic)
    private val timeline = AudioTimeline(SAMPLE_RATE, FRAME_SAMPLES)
    private val readChunk = ByteArray(READ_CHUNK_BYTES)
    private val micFrame = ByteArray(FRAME_BYTES)
    private val deviceFrame = ByteArray(FRAME_BYTES)
    private val micSamples = ShortArray(FRAME_SAMPLES)
    private val deviceSamples = ShortArray(FRAME_SAMPLES)
    private val gained = ByteArray(FRAME_BYTES)
    private var framesSinceLog = 0
    private var framesDone = 0L
    private var shortMicFrames = 0
    private var shortDeviceFrames = 0
    private var micLevel = 1f
    private var deviceDuck = 1f
    private var voiceHeard = false
    private var micEnergy = 0.0
    private var deviceEnergy = 0.0
    private var waitingSinceNanos = NOT_WAITING
    private val thread = Thread(::captureLoop, THREAD_NAME)

    @Volatile private var paused = false

    @Volatile private var stopRequested = false

    @Volatile private var aborted = false

    fun start() {
        codec.start()
        for (source in sources) source.record.startRecording()
        thread.start()
    }

    /** While paused the source is still read, so nothing stale is left behind, but dropped. */
    fun setPaused(value: Boolean) {
        paused = value
    }

    /** Ends the recording: the thread flushes what is left and queues the end of stream by itself. */
    fun finish() {
        stopRequested = true
    }

    fun release() {
        aborted = true
        stopRequested = true
        thread.interrupt()
        runCatching { thread.join(JOIN_TIMEOUT_MS) }
        runCatching { codec.stop() }
        runCatching { codec.release() }
        for (source in sources) source.release()
        dump?.close()
    }

    private fun captureLoop() {
        try {
            while (!stopRequested) {
                pump()
                Thread.sleep(IDLE_SLEEP_MS)
            }
        } catch (_: InterruptedException) {
            // release() asked the thread to give up.
        } finally {
            if (!aborted) closeStream()
        }
    }

    private fun pump() {
        readSource()
        if (paused) {
            for (source in sources) source.ring.clear()
            return
        }
        var emitted = 0
        while (emitted < MAX_FRAMES_PER_PASS && timeline.framesDue(clockMicros()) > 0 && emitFrame()) emitted++
    }

    private fun readSource() {
        for (source in sources) {
            do {
                val count = source.record.read(readChunk, 0, readChunk.size, AudioRecord.READ_NON_BLOCKING)
                if (count > 0) source.ring.write(readChunk, count)
            } while (count == readChunk.size)
        }
    }

    /** Takes one frame out of the ring and queues it; false if the codec had no room or the ring is still short. */
    private fun emitFrame(): Boolean {
        if (sources.any { it.ring.size < FRAME_BYTES } && !waitedLongEnough()) return false
        val index = codec.dequeueInputBuffer(FRAME_WAIT_US)
        val input = if (index >= 0) codec.getInputBuffer(index) else null
        if (input == null) return false
        waitingSinceNanos = NOT_WAITING
        input.clear()
        input.put(gained, 0, nextFrame())
        codec.queueInputBuffer(index, 0, FRAME_BYTES, timeline.nextPtsMicros(clockMicros()), 0)
        return true
    }

    private fun waitedLongEnough(): Boolean {
        val now = System.nanoTime()
        if (waitingSinceNanos == NOT_WAITING) waitingSinceNanos = now
        return now - waitingSinceNanos >= READY_GRACE_NANOS
    }

    /**
     * Silence pads a frame that came up short, and the gain of the source is applied to it. With both sources the
     * microphone is already free of the speaker (the system takes it out, as it knows what the speaker plays), so the
     * voice is levelled and added to the clean sound of the device.
     */
    private fun nextFrame(): Int {
        if (mic != null && device != null) return nextMixedFrame(mic, device)
        val single = mic ?: device ?: return FRAME_BYTES
        readFrame(single, micFrame)
        PcmMixer.mix(micFrame, FRAME_BYTES, single.gain, micFrame, 0, 0f, gained)
        return FRAME_BYTES
    }

    private fun nextMixedFrame(
        mic: AudioSource,
        device: AudioSource,
    ): Int {
        if (!readFrame(mic, micFrame)) shortMicFrames++
        if (!readFrame(device, deviceFrame)) shortDeviceFrames++
        toSamples(micFrame, micSamples)
        toSamples(deviceFrame, deviceSamples)
        val level = levelMic(micSamples)
        PcmMixer.mix(micFrame, FRAME_BYTES, level, deviceFrame, FRAME_BYTES, device.gain * duckDevice(), gained)
        dump?.frame(micFrame, deviceFrame, gained)
        framesDone++
        logLevels()
        return FRAME_BYTES
    }

    /**
     * The microphone has no automatic gain here, so a slow leveler brings the voice to a steady loudness. Under the
     * gate there is no voice, only what the system left of the speaker, and that is not made louder.
     */
    private fun levelMic(samples: ShortArray): Float {
        var sum = 0.0
        for (sample in samples) sum += sample.toDouble() * sample
        val rms = sqrt(sum / samples.size)
        voiceHeard = rms > LEVEL_GATE_RMS
        if (voiceHeard) {
            val wanted = (LEVEL_TARGET_RMS / rms).toFloat().coerceIn(MIN_LEVEL, MAX_LEVEL)
            micLevel += (wanted - micLevel) * if (wanted < micLevel) LEVEL_ATTACK else LEVEL_RELEASE
        }
        return micLevel
    }

    /** The sound of the device steps back while a voice is heard over it, and comes back slowly after. */
    private fun duckDevice(): Float {
        val wanted = if (voiceHeard) DUCK_GAIN else 1f
        deviceDuck += (wanted - deviceDuck) * if (wanted < deviceDuck) DUCK_ATTACK else DUCK_RELEASE
        return deviceDuck
    }

    /** Fills [target] from the ring, padding with silence; false when the ring had less than a whole frame. */
    private fun readFrame(
        source: AudioSource,
        target: ByteArray,
    ): Boolean {
        val size = source.ring.read(target, FRAME_BYTES)
        target.fill(0, size, FRAME_BYTES)
        return size == FRAME_BYTES
    }

    private fun toSamples(
        bytes: ByteArray,
        samples: ShortArray,
    ) {
        for (index in samples.indices) {
            val high = bytes[index * 2 + 1].toInt() shl Byte.SIZE_BITS
            samples[index] = (high or (bytes[index * 2].toInt() and 0xFF)).toShort()
        }
    }

    private fun toBytes(
        samples: ShortArray,
        bytes: ByteArray,
    ) {
        for (index in samples.indices) {
            bytes[index * 2] = samples[index].toByte()
            bytes[index * 2 + 1] = (samples[index].toInt() shr Byte.SIZE_BITS).toByte()
        }
    }

    /** How loud the microphone and the device sound are, every few seconds, to see in the log what is being heard. */
    private fun logLevels() {
        micEnergy += energyOf(micSamples)
        deviceEnergy += energyOf(deviceSamples)
        if (++framesSinceLog < LOG_EVERY_FRAMES) return
        val samples = framesSinceLog.toDouble() * FRAME_SAMPLES
        val micDb = decibels(sqrt(micEnergy / samples))
        val deviceDb = decibels(sqrt(deviceEnergy / samples))
        framesSinceLog = 0
        micEnergy = 0.0
        deviceEnergy = 0.0
        Log.d(LOG_TAG, "levels mic=%.1f dBFS device=%.1f dBFS gain=%.1f".format(micDb, deviceDb, micLevel))
        dump?.note("state", framesDone, "mic=$micDb device=$deviceDb shortMic=$shortMicFrames shortDevice=$shortDeviceFrames")
    }

    private fun energyOf(samples: ShortArray): Double {
        var sum = 0.0
        for (sample in samples) sum += sample.toDouble() * sample
        return sum
    }

    private fun decibels(rms: Double) = if (rms <= 0.0) -99.0 else 20 * log10(rms / Short.MAX_VALUE)

    private fun closeStream() {
        for (source in sources) runCatching { source.record.stop() }
        runCatching {
            readSource()
            if (sources.any { it.ring.size > 0 }) emitFrame()
        }
        runCatching { queueEndOfStream() }
    }

    private fun queueEndOfStream() {
        repeat(END_OF_STREAM_ATTEMPTS) {
            if (aborted) return
            val index = codec.dequeueInputBuffer(END_OF_STREAM_WAIT_US)
            if (index >= 0) {
                val pts = timeline.endPtsMicros(clockMicros())
                codec.queueInputBuffer(index, 0, 0, pts, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                return
            }
        }
    }

    companion object {
        private const val SAMPLE_RATE = 44_100
        private const val CHANNEL_COUNT = 1
        private const val BYTES_PER_SAMPLE = 2
        private const val AAC_BITRATE = 128_000
        private const val MIN_BUFFER_BYTES = 16_384
        private const val FRAME_SAMPLES = SAMPLE_RATE / 50
        private const val FRAME_BYTES = FRAME_SAMPLES * BYTES_PER_SAMPLE
        private const val READ_CHUNK_BYTES = 4_096
        private const val MAX_FRAMES_PER_PASS = 3
        private const val IDLE_SLEEP_MS = 5L
        private const val FRAME_WAIT_US = 3_000L
        private const val END_OF_STREAM_WAIT_US = 20_000L
        private const val END_OF_STREAM_ATTEMPTS = 25
        private const val JOIN_TIMEOUT_MS = 1_000L
        private const val NOT_WAITING = -1L
        private const val READY_GRACE_NANOS = 60_000_000L
        private const val THREAD_NAME = "record-now-audio"
        private const val LEVEL_TARGET_RMS = 5_000.0
        private const val LEVEL_GATE_RMS = 1_200.0
        private const val MIN_LEVEL = 1f
        private const val MAX_LEVEL = 8f
        private const val LEVEL_ATTACK = 0.3f
        private const val LEVEL_RELEASE = 0.02f
        private const val DUCK_GAIN = 0.45f
        private const val DUCK_ATTACK = 0.3f
        private const val DUCK_RELEASE = 0.03f
        private const val LOG_TAG = "AudioCapture"
        private const val LOG_EVERY_FRAMES = 250
        private const val MILLIS_PER_SECOND = 1_000
        private const val MIC_GAIN = 2.5f

        private const val DEVICE_GAIN = 1f

        /** About 200 ms of mono 16-bit PCM. */
        const val RING_BYTES = SAMPLE_RATE / 5 * BYTES_PER_SAMPLE

        fun create(
            context: Context,
            projection: MediaProjection,
            mode: AudioMode,
            clockMicros: () -> Long,
        ): AudioCapture {
            require(mode != AudioMode.NONE)
            if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                throw RecordingException.AudioPermissionMissing()
            }
            val channelMask = AudioFormat.CHANNEL_IN_MONO
            val minBuffer = AudioRecord.getMinBufferSize(SAMPLE_RATE, channelMask, AudioFormat.ENCODING_PCM_16BIT)
            val bufferSize = maxOf(minBuffer * 2, MIN_BUFFER_BYTES)
            val pcm =
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(channelMask)
                    .build()

            val device =
                if (mode == AudioMode.DEVICE || mode == AudioMode.BOTH) {
                    buildPlaybackSource(projection, pcm, bufferSize)
                } else {
                    null
                }
            var mic: AudioSource? = null
            try {
                if (mode == AudioMode.MIC || mode == AudioMode.BOTH) mic = buildMicSource(pcm, bufferSize, mixed = mode == AudioMode.BOTH)
                if (listOfNotNull(device, mic).any { it.record.state != AudioRecord.STATE_INITIALIZED }) {
                    throw RecordingException.AudioCaptureUnavailable()
                }
                val dump = if (mode == AudioMode.BOTH) AecDump.openIfEnabled(context) else null
                return AudioCapture(mic, device, createAacEncoder(), dump, clockMicros)
            } catch (error: Throwable) {
                mic?.release()
                device?.release()
                throw error
            }
        }

        /**
         * The communication source is tuned for voice, so the system takes the speaker out of the microphone (it knows
         * what the speaker plays), quiets the noise and levels the voice with its own effects; plain MIC is the
         * fallback. When the microphone is [mixed] with the device sound the leveling is left to [levelMic].
         */
        private fun buildMicSource(
            pcm: AudioFormat,
            bufferSize: Int,
            mixed: Boolean = false,
        ): AudioSource {
            val preferred =
                runCatching { buildMicRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION, pcm, bufferSize) }
                    .getOrNull()
            val record =
                if (preferred?.state == AudioRecord.STATE_INITIALIZED) {
                    preferred
                } else {
                    preferred?.release()
                    buildMicRecord(MediaRecorder.AudioSource.MIC, pcm, bufferSize)
                }
            return AudioSource(
                record,
                if (mixed) 1f else MIC_GAIN,
                voiceEffects(record.audioSessionId, automaticGain = !mixed),
            )
        }

        private fun voiceEffects(
            sessionId: Int,
            automaticGain: Boolean,
        ): List<AudioEffect> =
            listOfNotNull(
                effect(AcousticEchoCanceler.isAvailable()) { AcousticEchoCanceler.create(sessionId) },
                effect(NoiseSuppressor.isAvailable()) { NoiseSuppressor.create(sessionId) },
                effect(automaticGain && AutomaticGainControl.isAvailable()) { AutomaticGainControl.create(sessionId) },
            )

        private fun effect(
            available: Boolean,
            create: () -> AudioEffect?,
        ): AudioEffect? = runCatching { if (available) create()?.also { it.enabled = true } else null }.getOrNull()

        // RECORD_AUDIO is verified at the top of create(), the only caller.
        @SuppressLint("MissingPermission")
        private fun buildMicRecord(
            audioSource: Int,
            pcm: AudioFormat,
            bufferSize: Int,
        ): AudioRecord =
            AudioRecord.Builder()
                .setAudioSource(audioSource)
                .setAudioFormat(pcm)
                .setBufferSizeInBytes(bufferSize)
                .build()

        // RECORD_AUDIO is verified at the top of create(), the only caller.
        @SuppressLint("MissingPermission")
        private fun buildPlaybackSource(
            projection: MediaProjection,
            pcm: AudioFormat,
            bufferSize: Int,
        ): AudioSource {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) throw RecordingException.DeviceAudioUnsupported()
            val capture =
                AudioPlaybackCaptureConfiguration.Builder(projection)
                    .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                    .addMatchingUsage(AudioAttributes.USAGE_GAME)
                    .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                    .build()
            val record =
                AudioRecord.Builder()
                    .setAudioFormat(pcm)
                    .setBufferSizeInBytes(bufferSize)
                    .setAudioPlaybackCaptureConfig(capture)
                    .build()
            return AudioSource(record, DEVICE_GAIN)
        }

        private fun createAacEncoder(): MediaCodec {
            val format =
                MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, SAMPLE_RATE, CHANNEL_COUNT).apply {
                    setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                    setInteger(MediaFormat.KEY_BIT_RATE, AAC_BITRATE)
                    setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, FRAME_BYTES)
                }
            return MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).also {
                it.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            }
        }
    }
}
