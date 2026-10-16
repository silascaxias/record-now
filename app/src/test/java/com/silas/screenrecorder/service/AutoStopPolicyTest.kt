package com.silas.screenrecorder.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AutoStopPolicyTest {
    private val plenty = 10L * AutoStopPolicy.MIN_FREE_BYTES

    private fun reason(
        recordedMillis: Long = 0,
        limitMinutes: Int = 0,
        stopOnLowStorage: Boolean = true,
        freeBytes: Long? = plenty,
    ) = AutoStopPolicy.reasonFor(recordedMillis, limitMinutes, stopOnLowStorage, freeBytes)

    @Test
    fun `nothing happens with no limit and enough space`() {
        assertNull(reason(recordedMillis = 10 * 60 * 60_000L))
    }

    @Test
    fun `the time limit is not reached one millisecond early`() {
        assertNull(reason(recordedMillis = 5 * 60_000L - 1, limitMinutes = 5))
    }

    @Test
    fun `the time limit is reached exactly on time`() {
        assertEquals(AutoStopReason.TimeLimit, reason(recordedMillis = 5 * 60_000L, limitMinutes = 5))
    }

    @Test
    fun `a limit of zero never stops by time`() {
        assertNull(reason(recordedMillis = Long.MAX_VALUE, limitMinutes = 0))
    }

    @Test
    fun `low storage stops the recording`() {
        assertEquals(AutoStopReason.LowStorage, reason(freeBytes = AutoStopPolicy.MIN_FREE_BYTES - 1))
    }

    @Test
    fun `exactly the minimum free space is still enough`() {
        assertNull(reason(freeBytes = AutoStopPolicy.MIN_FREE_BYTES))
    }

    @Test
    fun `low storage is ignored when the switch is off`() {
        assertNull(reason(stopOnLowStorage = false, freeBytes = 0))
    }

    @Test
    fun `unknown free space never stops`() {
        assertNull(reason(freeBytes = null))
    }

    @Test
    fun `the time limit wins when both apply`() {
        assertEquals(
            AutoStopReason.TimeLimit,
            reason(recordedMillis = 60_000L, limitMinutes = 1, freeBytes = 0),
        )
    }
}
