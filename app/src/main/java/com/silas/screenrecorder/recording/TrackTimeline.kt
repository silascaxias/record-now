package com.silas.screenrecorder.recording

/**
 * Turns the timestamps an encoder produced into the ones written to the file: the track
 * starts at zero, paused time is removed and time only ever moves forward. The muxer rejects
 * a sample that is older than the previous one, which would otherwise end the recording.
 */
internal class TrackTimeline {
    private var originUs: Long? = null
    private var lastUs = -1L

    fun map(
        sourceUs: Long,
        pausedUs: Long,
    ): Long {
        val origin = originUs ?: sourceUs.also { originUs = it }
        val wanted = maxOf(0L, sourceUs - origin - pausedUs)
        val mapped = if (wanted > lastUs) wanted else lastUs + 1
        lastUs = mapped
        return mapped
    }
}
