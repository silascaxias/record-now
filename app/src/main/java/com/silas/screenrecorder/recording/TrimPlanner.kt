package com.silas.screenrecorder.recording

/** The part of a video that will actually be copied, in microseconds. */
data class TrimRange(val startUs: Long, val endUs: Long)

/**
 * A lossless cut can only begin on a keyframe, so the range the user picked is widened to the
 * nearest keyframes around it instead of re-encoding.
 */
object TrimPlanner {
    /**
     * @param keyframesUs sorted timestamps of the video's sync samples.
     * @return null when the picked range is empty or inverted.
     */
    fun plan(
        keyframesUs: List<Long>,
        durationUs: Long,
        startUs: Long,
        endUs: Long,
    ): TrimRange? {
        val start = startUs.coerceAtLeast(0)
        val end = endUs.coerceAtMost(durationUs)
        if (end <= start) return null
        val snappedStart = keyframesUs.lastOrNull { it <= start } ?: 0L
        val snappedEnd = keyframesUs.firstOrNull { it >= end } ?: durationUs
        return TrimRange(snappedStart, snappedEnd)
    }
}
