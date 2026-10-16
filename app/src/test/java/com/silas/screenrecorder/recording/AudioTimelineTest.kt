package com.silas.screenrecorder.recording

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioTimelineTest {
    private val timeline = AudioTimeline(sampleRate = 44_100, frameSamples = 882)

    @Test
    fun `the first frame is stamped with the anchor`() {
        assertEquals(5_000_000L, timeline.nextPtsMicros(5_000_000L))
    }

    @Test
    fun `frames are spaced exactly one frame duration apart`() {
        val stamps = List(100) { timeline.nextPtsMicros(1_000L + it * 7L) }
        stamps.zipWithNext().forEach { (a, b) -> assertEquals(20_000L, b - a) }
    }

    @Test
    fun `the stamps ignore a jittery clock and never go backwards`() {
        val clock = listOf(0L, 30_000L, 29_000L, 90_000L, 50_000L)
        val stamps = clock.map { timeline.nextPtsMicros(it) }
        assertEquals(listOf(0L, 20_000L, 40_000L, 60_000L, 80_000L), stamps)
    }

    @Test
    fun `the first frame is due at once and the next after one frame duration`() {
        assertEquals(1, timeline.framesDue(100L))
        timeline.nextPtsMicros(100L)
        assertEquals(0, timeline.framesDue(100L))
        assertEquals(0, timeline.framesDue(19_999L + 100L))
        assertEquals(1, timeline.framesDue(20_000L + 100L))
    }

    @Test
    fun `a late capture thread finds the missed frames due`() {
        timeline.nextPtsMicros(0L)
        assertEquals(5, timeline.framesDue(100_000L))
    }

    @Test
    fun `a clock that does not advance across a pause produces no extra frames`() {
        timeline.nextPtsMicros(0L)
        timeline.nextPtsMicros(20_000L)
        assertEquals(0, timeline.framesDue(39_000L))
        assertEquals(0, timeline.framesDue(39_000L))
        assertEquals(40_000L, timeline.nextPtsMicros(40_000L))
    }

    @Test
    fun `the end stamp follows the last frame`() {
        timeline.nextPtsMicros(1_000L)
        timeline.nextPtsMicros(1_000L)
        assertEquals(41_000L, timeline.endPtsMicros(999_999L))
    }

    @Test
    fun `before any frame the end stamp is the current time`() {
        assertEquals(777L, timeline.endPtsMicros(777L))
    }

    @Test
    fun `a clock before the anchor never reports negative frames`() {
        timeline.nextPtsMicros(10_000L)
        assertTrue(timeline.framesDue(0L) >= 0)
    }
}
