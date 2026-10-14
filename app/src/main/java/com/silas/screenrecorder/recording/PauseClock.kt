package com.silas.screenrecorder.recording

/** Accumulates the time spent paused so it can be removed from sample timestamps. */
class PauseClock(private val nanoTime: () -> Long = System::nanoTime) {
    private var pauseStartNanos: Long? = null
    private var pausedNanos = 0L

    @Synchronized
    fun begin() {
        pauseStartNanos = nanoTime()
    }

    @Synchronized
    fun end() {
        pauseStartNanos?.let { pausedNanos += nanoTime() - it }
        pauseStartNanos = null
    }

    /** Completed pauses only; a pause still in progress is not included. */
    @Synchronized
    fun totalMicros(): Long = pausedNanos / 1_000
}
