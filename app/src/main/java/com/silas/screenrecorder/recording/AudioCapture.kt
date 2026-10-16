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
    private val source: AudioSource,
    val codec: MediaCodec,
    /** Time the first frame is anchored to; it must not include paused time. */
    private val clockMicros: () -> Long,
) {
    private val timeline = AudioTimeline(SAMPLE_RATE, FRAME_SAMPLES)
    private val readChunk = ByteArray(READ_CHUNK_BYTES)
    private val frame = ByteArray(FRAME_BYTES)
    private val gained = ByteArray(FRAME_BYTES)
    private var waitingSinceNanos = NOT_WAITING
    private val thread = Thread(::captureLoop, THREAD_NAME)

    @Volatile private var paused = false

    @Volatile private var stopRequested = false

    @Volatile private var aborted = false

    fun start() {
        codec.start()
        source.record.startRecording()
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
        source.release()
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
            source.ring.clear()
            return
        }
        var emitted = 0
        while (emitted < MAX_FRAMES_PER_PASS && timeline.framesDue(clockMicros()) > 0 && emitFrame()) emitted++
    }

    private fun readSource() {
        do {
            val count = source.record.read(readChunk, 0, readChunk.size, AudioRecord.READ_NON_BLOCKING)
            if (count > 0) source.ring.write(readChunk, count)
        } while (count == readChunk.size)
    }

    /** Takes one frame out of the ring and queues it; false if the codec had no room or the ring is still short. */
    private fun emitFrame(): Boolean {
        if (source.ring.size < FRAME_BYTES && !waitedLongEnough()) return false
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

    /** Silence pads a frame that came up short, and the gain of the source is applied to it. */
    private fun nextFrame(): Int {
        val size = source.ring.read(frame, FRAME_BYTES)
        frame.fill(0, size, FRAME_BYTES)
        PcmMixer.mix(frame, FRAME_BYTES, source.gain, frame, 0, 0f, gained)
        return FRAME_BYTES
    }

    private fun closeStream() {
        runCatching { source.record.stop() }
        runCatching {
            readSource()
            if (source.ring.size > 0) emitFrame()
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

            val source =
                if (mode == AudioMode.MIC) {
                    buildMicSource(pcm, bufferSize)
                } else {
                    buildPlaybackSource(projection, pcm, bufferSize)
                }
            try {
                if (source.record.state != AudioRecord.STATE_INITIALIZED) {
                    throw RecordingException.AudioCaptureUnavailable()
                }
                return AudioCapture(source, createAacEncoder(), clockMicros)
            } catch (error: Throwable) {
                source.release()
                throw error
            }
        }

        /**
         * The communication source is tuned for voice, so the system tries to cancel the speaker, quiet the noise
         * and level the voice with its own effects; plain MIC is the fallback.
         */
        private fun buildMicSource(
            pcm: AudioFormat,
            bufferSize: Int,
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
            return AudioSource(record, MIC_GAIN, voiceEffects(record.audioSessionId))
        }

        private fun voiceEffects(sessionId: Int): List<AudioEffect> =
            listOfNotNull(
                effect(AcousticEchoCanceler.isAvailable()) { AcousticEchoCanceler.create(sessionId) },
                effect(NoiseSuppressor.isAvailable()) { NoiseSuppressor.create(sessionId) },
                effect(AutomaticGainControl.isAvailable()) { AutomaticGainControl.create(sessionId) },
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
