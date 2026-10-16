package com.silas.screenrecorder.recording

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer

/** What the planner needs to know about a video. */
data class VideoProbe(val durationUs: Long, val keyframesUs: List<Long>)

/** Reads and cuts videos; an interface so the screen logic can be tested without a codec. */
interface TrimEngine {
    suspend fun probe(source: Uri): VideoProbe

    suspend fun trim(
        source: Uri,
        output: File,
        range: TrimRange,
    )
}

/** Copies the compressed samples between two keyframes into a new MP4, so nothing is re-encoded. */
class VideoTrimmer(
    private val context: Context,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : TrimEngine {
    override suspend fun probe(source: Uri): VideoProbe =
        withContext(io) {
            withExtractor(source) { extractor ->
                val track = extractor.videoTrack()
                val durationUs = extractor.getTrackFormat(track).getLong(MediaFormat.KEY_DURATION)
                extractor.selectTrack(track)
                VideoProbe(durationUs, extractor.keyframeTimes())
            }
        }

    override suspend fun trim(
        source: Uri,
        output: File,
        range: TrimRange,
    ) = withContext(io) {
        withExtractor(source) { extractor ->
            val muxer = MediaMuxer(output.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            try {
                copy(extractor, muxer, range)
            } finally {
                muxer.release()
            }
        }
    }

    private fun copy(
        extractor: MediaExtractor,
        muxer: MediaMuxer,
        range: TrimRange,
    ) {
        val outputIndex = mutableMapOf<Int, Int>()
        var bufferSize = MIN_BUFFER_BYTES
        for (track in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(track)
            if (!format.isVideoOrAudio()) continue
            extractor.selectTrack(track)
            outputIndex[track] = muxer.addTrack(format)
            if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                bufferSize = maxOf(bufferSize, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
            }
            if (format.containsKey(MediaFormat.KEY_ROTATION)) {
                muxer.setOrientationHint(format.getInteger(MediaFormat.KEY_ROTATION))
            }
        }
        muxer.start()
        extractor.seekTo(range.startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
        writeSamples(extractor, muxer, outputIndex, range, ByteBuffer.allocate(bufferSize))
        muxer.stop()
    }

    private fun writeSamples(
        extractor: MediaExtractor,
        muxer: MediaMuxer,
        outputIndex: Map<Int, Int>,
        range: TrimRange,
        buffer: ByteBuffer,
    ) {
        val info = MediaCodec.BufferInfo()
        val finished = mutableSetOf<Int>()
        while (finished.size < outputIndex.size) {
            val track = extractor.sampleTrackIndex
            val timeUs = extractor.sampleTime
            if (track < 0 || timeUs < 0) break
            if (timeUs >= range.endUs) {
                finished += track
            } else if (timeUs >= range.startUs) {
                info.set(0, extractor.readSampleData(buffer, 0), timeUs - range.startUs, extractor.bufferFlags())
                muxer.writeSampleData(outputIndex.getValue(track), buffer, info)
            }
            if (!extractor.advance()) break
        }
    }

    /** The extractor's sample flags use their own constants; the muxer wants codec buffer flags. */
    private fun MediaExtractor.bufferFlags(): Int =
        if (sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0

    private fun MediaExtractor.keyframeTimes(): List<Long> {
        val times = mutableListOf<Long>()
        do {
            if (sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) times += sampleTime
        } while (advance())
        return times
    }

    private fun MediaExtractor.videoTrack(): Int =
        (0 until trackCount).firstOrNull {
            getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
        } ?: throw IllegalArgumentException("The file has no video track")

    private fun MediaFormat.isVideoOrAudio(): Boolean {
        val mime = getString(MediaFormat.KEY_MIME).orEmpty()
        return mime.startsWith("video/") || mime.startsWith("audio/")
    }

    private inline fun <T> withExtractor(
        source: Uri,
        block: (MediaExtractor) -> T,
    ): T {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, source, null)
            return block(extractor)
        } finally {
            extractor.release()
        }
    }

    private companion object {
        const val MIN_BUFFER_BYTES = 1 shl 20
    }
}
