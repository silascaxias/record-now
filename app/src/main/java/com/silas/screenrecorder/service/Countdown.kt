package com.silas.screenrecorder.service

import kotlinx.coroutines.delay

/** Calls [onTick] with [seconds], then each smaller number, once per second; zero does nothing. */
suspend fun runCountdown(
    seconds: Int,
    onTick: (remaining: Int) -> Unit,
) {
    for (remaining in seconds downTo 1) {
        onTick(remaining)
        delay(1_000)
    }
}
