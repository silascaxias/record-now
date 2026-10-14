package com.silas.screenrecorder.recording

import org.junit.Assert.assertEquals
import org.junit.Test

class PauseClockTest {
    private var nowNanos = 0L
    private val clock = PauseClock(nanoTime = { nowNanos })

    @Test
    fun `a clock that was never paused reports zero`() {
        assertEquals(0L, clock.totalMicros())
    }

    @Test
    fun `a finished pause is reported in microseconds`() {
        clock.begin()
        nowNanos += 2_500_000
        clock.end()

        assertEquals(2_500L, clock.totalMicros())
    }

    @Test
    fun `several pauses add up`() {
        clock.begin()
        nowNanos += 1_000_000
        clock.end()
        nowNanos += 9_000_000
        clock.begin()
        nowNanos += 3_000_000
        clock.end()

        assertEquals(4_000L, clock.totalMicros())
    }

    @Test
    fun `a pause still in progress is not counted yet`() {
        clock.begin()
        nowNanos += 5_000_000

        assertEquals(0L, clock.totalMicros())
    }

    @Test
    fun `ending without a matching begin changes nothing`() {
        nowNanos += 5_000_000
        clock.end()

        assertEquals(0L, clock.totalMicros())
    }

    @Test
    fun `ending twice counts the pause only once`() {
        clock.begin()
        nowNanos += 1_000_000
        clock.end()
        nowNanos += 7_000_000
        clock.end()

        assertEquals(1_000L, clock.totalMicros())
    }
}
