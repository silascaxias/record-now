package com.silas.screenrecorder.recording

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.os.Bundle
import android.view.Surface

/** H.264 encoder fed by the surface that the virtual display draws into. */
internal class VideoEncoder(size: CaptureSize, bitrate: Int) {
    val codec: MediaCodec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
    val inputSurface: Surface

    init {
        val format =
            MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, size.width, size.height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
                setInteger(MediaFormat.KEY_FRAME_RATE, FRAME_RATE)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, KEY_FRAME_INTERVAL_SECONDS)
            }
        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            inputSurface = codec.createInputSurface()
        } catch (error: Throwable) {
            codec.release()
            throw error
        }
    }

    fun start() = codec.start()

    fun signalEndOfInput() = codec.signalEndOfInputStream()

    /** Asks for a key frame so playback can start cleanly right after a pause. */
    fun requestKeyFrame() {
        runCatching {
            codec.setParameters(Bundle().apply { putInt(MediaCodec.PARAMETER_KEY_REQUEST_SYNC_FRAME, 0) })
        }
    }

    fun release() {
        runCatching { inputSurface.release() }
        runCatching { codec.stop() }
        runCatching { codec.release() }
    }

    private companion object {
        const val FRAME_RATE = 30
        const val KEY_FRAME_INTERVAL_SECONDS = 1
    }
}
