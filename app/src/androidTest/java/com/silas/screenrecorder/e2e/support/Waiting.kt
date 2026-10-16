package com.silas.screenrecorder.e2e.support

import android.os.SystemClock

private const val POLL_INTERVAL_MS = 100L

/** Polls [condition] until it holds or [timeoutMs] passes; returns whether it held. */
fun waitUntil(
    timeoutMs: Long,
    condition: () -> Boolean,
): Boolean {
    val deadline = SystemClock.elapsedRealtime() + timeoutMs
    while (SystemClock.elapsedRealtime() < deadline) {
        if (condition()) return true
        SystemClock.sleep(POLL_INTERVAL_MS)
    }
    return condition()
}
