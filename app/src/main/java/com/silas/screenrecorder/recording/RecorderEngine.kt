package com.silas.screenrecorder.recording

import android.content.Context
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaCodec
import android.media.projection.MediaProjection
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Records the screen (and optionally audio) into an MP4.
 *
 * Usage: [start] on the main thread, then [encode] from a coroutine until it returns.
 * [requestStop] ends the recording; [encode] returns after the file is finalized.
 */
class RecorderEngine(
    context: Context,
    private val projection: MediaProjection,
    private val config: RecordingConfig,
) {
    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val running = AtomicBoolean(false)
    private val paused = AtomicBoolean(false)
    private val pauseClock = PauseClock()

    private var muxer: MuxerSink? = null
    private var video: VideoEncoder? = null
    private var audio: AudioCapture? = null
    private var virtualDisplay: VirtualDisplay? = null

    fun start() {
        muxer = MuxerSink(config.output, expectAudio = config.audioMode != AudioMode.NONE)
        val videoEncoder = VideoEncoder(config.size, config.bitrate).also { video = it }
        if (config.audioMode != AudioMode.NONE) {
            audio = AudioCapture.create(appContext, projection, config.audioMode, ::audioClockMicros)
        }

        projection.registerCallback(
            object : MediaProjection.Callback() {
                override fun onStop() = requestStop()
            },
            main,
        )

        videoEncoder.start()
        audio?.start()
        virtualDisplay =
            projection.createVirtualDisplay(
                VIRTUAL_DISPLAY_NAME, config.size.width, config.size.height, config.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, videoEncoder.inputSurface, null, null,
            )
        running.set(true)
    }

    /**
     * The clock and the flag change in an order that never lets the encode thread see the new
     * flag with the old paused total: a sample written in between would get a wrong timestamp.
     */
    fun setPaused(value: Boolean) {
        if (!running.get() || paused.get() == value) return
        if (value) {
            pauseClock.begin()
            paused.set(true)
        } else {
            pauseClock.end()
            paused.set(false)
            video?.requestKeyFrame()
        }
    }

    fun requestStop() {
        if (!running.compareAndSet(true, false)) return
        if (paused.get()) {
            pauseClock.end()
            paused.set(false)
        }
    }

    /** Releases partially prepared resources when [start] fails. */
    fun abortStart() {
        running.set(false)
        releaseAll()
    }

    /**
     * Runs the encoder loop on a dedicated thread until [requestStop] is called and both
     * codecs reach end of stream, then releases everything. Rethrows an encoder failure.
     */
    suspend fun encode() {
        val encoderThread = Executors.newSingleThreadExecutor { Thread(it, ENCODER_THREAD_NAME) }
        try {
            withContext(encoderThread.asCoroutineDispatcher()) {
                try {
                    encodeLoop()
                } finally {
                    releaseAll()
                }
            }
        } finally {
            encoderThread.shutdown()
        }
    }

    private fun encodeLoop() {
        val videoEncoder = checkNotNull(video)
        val audioCapture = audio
        var videoEos = false
        var audioEos = audioCapture == null
        var videoInputEnded = false
        var audioInputEnded = audioCapture == null
        val videoInfo = MediaCodec.BufferInfo()
        val audioInfo = MediaCodec.BufferInfo()
        while (!videoEos || !audioEos) {
            if (running.get()) {
                audioCapture?.feed(end = false, paused = paused.get())
            } else {
                if (!videoInputEnded) {
                    videoInputEnded = true
                    videoEncoder.signalEndOfInput()
                    audioCapture?.stopRecording()
                }
                if (!audioInputEnded && audioCapture != null) {
                    audioInputEnded = audioCapture.feed(end = true, paused = paused.get())
                }
            }

            videoEos = drain(videoEncoder.codec, videoInfo, Track.VIDEO, videoEos)
            if (audioCapture != null) audioEos = drain(audioCapture.codec, audioInfo, Track.AUDIO, audioEos)
            if (running.get()) Thread.sleep(LOOP_SLEEP_MS)
        }
    }

    private fun drain(
        codec: MediaCodec,
        info: MediaCodec.BufferInfo,
        track: Track,
        alreadyEos: Boolean,
    ): Boolean {
        if (alreadyEos) return true
        val sink = checkNotNull(muxer)
        while (true) {
            val index = codec.dequeueOutputBuffer(info, 0)
            if (index == MediaCodec.INFO_TRY_AGAIN_LATER) return false
            if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                sink.addTrack(track, codec.outputFormat)
                continue
            }
            if (index < 0) continue
            val data = codec.getOutputBuffer(index)
            val isConfig = info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
            // Audio already left the paused time out of its timestamps and may still be draining
            // sound captured before the pause; only video is dropped while paused.
            val keep = track == Track.AUDIO || !paused.get()
            if (!isConfig && info.size > 0 && data != null && keep) {
                data.position(info.offset)
                data.limit(info.offset + info.size)
                val pausedUs = if (track == Track.VIDEO) pauseClock.totalMicros() else 0L
                sink.write(track, data, info, pausedUs)
            }
            val endOfStream = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
            codec.releaseOutputBuffer(index, false)
            if (endOfStream) return true
        }
    }

    private fun audioClockMicros(): Long = System.nanoTime() / 1_000 - pauseClock.totalMicros()

    /** Order matters: stop producing frames, then the codecs, then close the file. */
    private fun releaseAll() {
        runCatching { virtualDisplay?.release() }
        video?.release()
        audio?.release()
        runCatching { muxer?.close() }
        runCatching { projection.stop() }
    }

    private companion object {
        const val VIRTUAL_DISPLAY_NAME = "RecordNow"
        const val ENCODER_THREAD_NAME = "record-now-encoder"
        const val LOOP_SLEEP_MS = 3L
    }
}
