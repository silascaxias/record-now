package com.silas.screenrecorder.recording

/**
 * Gives audio frames timestamps by counting them, never by reading the clock per frame, so the
 * stamps are monotonic and evenly spaced no matter how late or jittery the capture thread is.
 * The clock is only used to anchor the first frame and to tell how many frames are due.
 */
internal class AudioTimeline(
    private val sampleRate: Int,
    private val frameSamples: Int,
) {
    private var anchorMicros: Long? = null
    private var samplesEmitted = 0L

    /** How many frames the clock says should already exist; the first one is due immediately. */
    fun framesDue(nowMicros: Long): Int {
        val anchor = anchorMicros ?: return 1
        val elapsedSamples = (nowMicros - anchor).coerceAtLeast(0L) * sampleRate / MICROS_PER_SECOND
        val due = elapsedSamples / frameSamples + 1 - samplesEmitted / frameSamples
        return due.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
    }

    /** Timestamp of the next frame, which counts as emitted from here on. */
    fun nextPtsMicros(nowMicros: Long): Long {
        if (anchorMicros == null) anchorMicros = nowMicros
        val pts = endPtsMicros(nowMicros)
        samplesEmitted += frameSamples
        return pts
    }

    /** Where the stream ends right now, for the end-of-stream marker. */
    fun endPtsMicros(nowMicros: Long): Long {
        val anchor = anchorMicros ?: return nowMicros
        return anchor + samplesEmitted * MICROS_PER_SECOND / sampleRate
    }

    private companion object {
        const val MICROS_PER_SECOND = 1_000_000L
    }
}
