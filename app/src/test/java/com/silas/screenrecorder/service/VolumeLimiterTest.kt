package com.silas.screenrecorder.service

import org.junit.Assert.assertEquals
import org.junit.Test

class VolumeLimiterTest {
    @Test
    fun `the limit is forty percent of the steps, rounded down`() {
        assertEquals(6, VolumeLimiter.capIndex(max = 15, percent = VolumeLimiter.PERCENT))
        assertEquals(10, VolumeLimiter.capIndex(max = 25, percent = VolumeLimiter.PERCENT))
        assertEquals(40, VolumeLimiter.capIndex(max = 100, percent = VolumeLimiter.PERCENT))
    }

    @Test
    fun `there is always at least the first step`() {
        assertEquals(1, VolumeLimiter.capIndex(max = 1, percent = VolumeLimiter.PERCENT))
        assertEquals(1, VolumeLimiter.capIndex(max = 0, percent = VolumeLimiter.PERCENT))
    }
}
