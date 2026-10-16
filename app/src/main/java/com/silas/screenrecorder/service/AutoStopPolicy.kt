package com.silas.screenrecorder.service

sealed interface AutoStopReason {
    data object TimeLimit : AutoStopReason

    data object LowStorage : AutoStopReason
}

/** Decides whether a running recording has to end by itself. */
object AutoStopPolicy {
    const val MIN_FREE_BYTES = 200L * 1024 * 1024
    private const val MILLIS_PER_MINUTE = 60_000L

    /** A [limitMinutes] of zero means no time limit; unknown free space ([freeBytes] null) never stops. */
    fun reasonFor(
        recordedMillis: Long,
        limitMinutes: Int,
        stopOnLowStorage: Boolean,
        freeBytes: Long?,
    ): AutoStopReason? =
        when {
            limitMinutes > 0 && recordedMillis >= limitMinutes * MILLIS_PER_MINUTE -> AutoStopReason.TimeLimit
            stopOnLowStorage && freeBytes != null && freeBytes < MIN_FREE_BYTES -> AutoStopReason.LowStorage
            else -> null
        }
}
