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
import android.media.projection.MediaProjection
import android.os.Build
import java.nio.ByteBuffer

/** Microphone, playback capture or both mixed together (one or two [records]), encoded to AAC. */
internal class AudioCapture private constructor(
    private val records: List<AudioRecord>,
    val codec: MediaCodec,
    /** Time stamped on audio going into the encoder; it must not include paused time. */
    private val clockMicros: () -> Long,
    private val discardBuffer: ByteBuffer,
) {
    private val firstPcm = ByteArray(discardBuffer.capacity())
    private val secondPcm = ByteArray(discardBuffer.capacity())
    private val mixedPcm = ByteArray(discardBuffer.capacity())

    fun start() {
        codec.start()
        for (record in records) record.startRecording()
    }

    fun stopRecording() {
        for (record in records) runCatching { record.stop() }
    }

    /**
     * Queues one input buffer to the encoder and returns true once the end-of-stream marker
     * has been queued. While [paused] nothing is queued: what the microphone captures is
     * dropped, so the encoder never sees a gap or a timestamp that moves backwards.
     */
    fun feed(
        end: Boolean,
        paused: Boolean,
    ): Boolean {
        if (paused && !end) {
            discardBuffer.clear()
            for (record in records) record.read(discardBuffer, discardBuffer.capacity(), AudioRecord.READ_NON_BLOCKING)
            return false
        }
        val index = codec.dequeueInputBuffer(DEQUEUE_TIMEOUT_US)
        if (index < 0) return false
        val input = codec.getInputBuffer(index)
        if (input == null) {
            val flags = if (end) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0
            codec.queueInputBuffer(index, 0, 0, nowMicros(), flags)
            return end
        }
        input.clear()
        if (end) {
            codec.queueInputBuffer(index, 0, 0, nowMicros(), MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            return true
        }
        codec.queueInputBuffer(index, 0, readInto(input), nowMicros(), 0)
        return false
    }

    private fun readInto(input: ByteBuffer): Int {
        if (records.size == 1) {
            return records[0].read(input, input.remaining(), AudioRecord.READ_NON_BLOCKING).coerceAtLeast(0)
        }
        val size = minOf(input.remaining(), mixedPcm.size)
        val first = records[0].read(firstPcm, 0, size, AudioRecord.READ_NON_BLOCKING).coerceAtLeast(0)
        val second = records[1].read(secondPcm, 0, size, AudioRecord.READ_NON_BLOCKING).coerceAtLeast(0)
        val mixed = PcmMixer.mix(firstPcm, first, secondPcm, second, mixedPcm)
        input.put(mixedPcm, 0, mixed)
        return mixed
    }

    fun release() {
        runCatching { codec.stop() }
        runCatching { codec.release() }
        for (record in records) runCatching { record.release() }
    }

    private fun nowMicros() = clockMicros()

    companion object {
        private const val SAMPLE_RATE = 44_100
        private const val CHANNEL_COUNT = 1
        private const val AAC_BITRATE = 128_000
        private const val MIN_BUFFER_BYTES = 16_384
        private const val DEQUEUE_TIMEOUT_US = 10_000L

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

            val records = mutableListOf<AudioRecord>()
            try {
                if (mode != AudioMode.DEVICE) records += buildMicRecord(pcm, bufferSize)
                if (mode != AudioMode.MIC) records += buildPlaybackRecord(projection, pcm, bufferSize)
                if (records.any { it.state != AudioRecord.STATE_INITIALIZED }) {
                    throw RecordingException.AudioCaptureUnavailable()
                }
                return AudioCapture(
                    records,
                    createAacEncoder(bufferSize),
                    clockMicros,
                    ByteBuffer.allocateDirect(bufferSize),
                )
            } catch (error: Throwable) {
                records.forEach { it.release() }
                throw error
            }
        }

        // RECORD_AUDIO is verified at the top of create(), the only caller.
        @SuppressLint("MissingPermission")
        private fun buildMicRecord(
            pcm: AudioFormat,
            bufferSize: Int,
        ): AudioRecord =
            AudioRecord.Builder()
                .setAudioSource(MediaRecorder.AudioSource.MIC)
                .setAudioFormat(pcm)
                .setBufferSizeInBytes(bufferSize)
                .build()

        // RECORD_AUDIO is verified at the top of create(), the only caller.
        @SuppressLint("MissingPermission")
        private fun buildPlaybackRecord(
            projection: MediaProjection,
            pcm: AudioFormat,
            bufferSize: Int,
        ): AudioRecord {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) throw RecordingException.DeviceAudioUnsupported()
            val capture =
                AudioPlaybackCaptureConfiguration.Builder(projection)
                    .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                    .addMatchingUsage(AudioAttributes.USAGE_GAME)
                    .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                    .build()
            return AudioRecord.Builder()
                .setAudioFormat(pcm)
                .setBufferSizeInBytes(bufferSize)
                .setAudioPlaybackCaptureConfig(capture)
                .build()
        }

        private fun createAacEncoder(bufferSize: Int): MediaCodec {
            val format =
                MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, SAMPLE_RATE, CHANNEL_COUNT).apply {
                    setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                    setInteger(MediaFormat.KEY_BIT_RATE, AAC_BITRATE)
                    setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, bufferSize)
                }
            return MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).also {
                it.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            }
        }
    }
}
