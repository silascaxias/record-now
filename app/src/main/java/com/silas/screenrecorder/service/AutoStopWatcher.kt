package com.silas.screenrecorder.service

import com.silas.screenrecorder.data.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Checks every few seconds whether the recording must stop by itself. Time spent paused is not counted, and
 * the settings are read on each check so a change made mid-recording applies.
 */
class AutoStopWatcher(
    private val scope: CoroutineScope,
    private val settings: suspend () -> AppSettings,
    private val freeBytes: suspend () -> Long?,
    private val onReason: (AutoStopReason) -> Unit,
) {
    private var job: Job? = null
    private var paused = false

    fun start() {
        stop()
        paused = false
        job = scope.launch { watch() }
    }

    fun setPaused(value: Boolean) {
        paused = value
    }

    fun stop() {
        job?.cancel()
        job = null
    }

    private suspend fun watch() {
        var recordedMillis = 0L
        while (true) {
            delay(CHECK_INTERVAL_MS)
            if (paused) continue
            recordedMillis += CHECK_INTERVAL_MS
            val reason = reasonAt(recordedMillis)
            if (reason != null) {
                onReason(reason)
                return
            }
        }
    }

    private suspend fun reasonAt(recordedMillis: Long): AutoStopReason? {
        val current = settings()
        return AutoStopPolicy.reasonFor(
            recordedMillis = recordedMillis,
            limitMinutes = current.autoStopMinutes,
            stopOnLowStorage = current.stopOnLowStorage,
            freeBytes = freeBytes(),
        )
    }

    companion object {
        const val CHECK_INTERVAL_MS = 5_000L
    }
}
