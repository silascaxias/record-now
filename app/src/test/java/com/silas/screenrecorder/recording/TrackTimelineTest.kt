package com.silas.screenrecorder.recording

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackTimelineTest {
    private val timeline = TrackTimeline()

    @Test
    fun `the first sample is the start of the track`() {
        assertEquals(0L, timeline.map(sourceUs = 5_000_000, pausedUs = 0))
    }

    @Test
    fun `later samples are measured from the first one`() {
        timeline.map(5_000_000, 0)

        assertEquals(40_000L, timeline.map(5_040_000, 0))
        assertEquals(1_000_000L, timeline.map(6_000_000, 0))
    }

    @Test
    fun `paused time is removed from the timeline`() {
        timeline.map(5_000_000, 0)
        timeline.map(6_000_000, 0)

        // 4 s pause between 6 s and 10 s: a sample taken at 10.02 s lands right after the 6 s one.
        assertEquals(1_020_000L, timeline.map(10_020_000, pausedUs = 4_000_000))
    }

    @Test
    fun `a timestamp before the track start is never negative`() {
        timeline.map(5_000_000, 0)

        assertEquals(1L, timeline.map(4_000_000, 0))
    }

    @Test
    fun `time never goes backwards even when the source does`() {
        timeline.map(5_000_000, 0)
        assertEquals(1_000_000L, timeline.map(6_000_000, 0))

        // The 75 ms step back seen when resuming used to make the muxer fail.
        assertEquals(1_000_001L, timeline.map(5_925_000, 0))
        assertEquals(1_000_002L, timeline.map(5_925_000, 0))
    }

    @Test
    fun `samples after a clamped one continue normally`() {
        timeline.map(5_000_000, 0)
        timeline.map(6_000_000, 0)
        timeline.map(5_925_000, 0)

        assertEquals(1_040_000L, timeline.map(6_040_000, 0))
    }

    @Test
    fun `every mapped timestamp is strictly increasing`() {
        timeline.map(1_000_000, 0)
        val sources = listOf(1_020_000L, 1_010_000L, 1_010_000L, 3_000_000L, 2_999_999L)

        val mapped = sources.map { timeline.map(it, 0) }

        assertTrue(mapped.zipWithNext().all { (a, b) -> a < b })
    }
}
