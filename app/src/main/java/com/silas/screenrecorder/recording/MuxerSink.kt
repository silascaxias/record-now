package com.silas.screenrecorder.recording

import android.media.MediaCodec
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.nio.ByteBuffer

/**
 * MP4 writer shared by the video and audio tracks of the encode loop. It starts once every
 * expected track has been added; each track's timestamps go through a [TrackTimeline].
 */
internal class MuxerSink(file: File, private val expectAudio: Boolean) {
    private val muxer = MediaMuxer(file.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    private val trackIndex = mutableMapOf<Track, Int>()
    private val timelines = Track.entries.associateWith { TrackTimeline() }
    private var started = false

    @Synchronized
    fun addTrack(
        track: Track,
        format: MediaFormat,
    ) {
        if (track !in trackIndex) trackIndex[track] = muxer.addTrack(format)
        val ready = Track.VIDEO in trackIndex && (!expectAudio || Track.AUDIO in trackIndex)
        if (!started && ready) {
            muxer.start()
            started = true
        }
    }

    /** [pausedUs] is the paused time to remove; pass 0 when the encoder input already excludes it. */
    @Synchronized
    fun write(
        track: Track,
        data: ByteBuffer,
        source: MediaCodec.BufferInfo,
        pausedUs: Long,
    ) {
        if (!started) return
        val adjusted =
            MediaCodec.BufferInfo().apply {
                set(
                    source.offset,
                    source.size,
                    timelines.getValue(track).map(source.presentationTimeUs, pausedUs),
                    source.flags,
                )
            }
        muxer.writeSampleData(trackIndex.getValue(track), data, adjusted)
    }

    @Synchronized
    fun close() {
        if (started) runCatching { muxer.stop() }
        muxer.release()
    }
}
