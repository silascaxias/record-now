package com.silas.screenrecorder.recording

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrimPlannerTest {
    private val keyframes = listOf(0L, 2_000_000L, 4_000_000L, 6_000_000L)
    private val duration = 7_000_000L

    private fun plan(
        start: Long,
        end: Long,
        frames: List<Long> = keyframes,
    ) = TrimPlanner.plan(frames, duration, start, end)

    @Test
    fun `the start snaps back and the end snaps forward to keyframes`() {
        assertEquals(TrimRange(2_000_000L, 6_000_000L), plan(start = 3_000_000L, end = 5_000_000L))
    }

    @Test
    fun `a range already on keyframes is kept`() {
        assertEquals(TrimRange(2_000_000L, 4_000_000L), plan(start = 2_000_000L, end = 4_000_000L))
    }

    @Test
    fun `a start before the first keyframe begins at zero`() {
        val frames = listOf(1_000_000L, 2_000_000L)

        assertEquals(TrimRange(0L, 1_000_000L), plan(start = 500_000L, end = 1_000_000L, frames = frames))
    }

    @Test
    fun `an end past the last keyframe runs to the end of the video`() {
        assertEquals(TrimRange(6_000_000L, duration), plan(start = 6_500_000L, end = 6_800_000L))
    }

    @Test
    fun `an end beyond the duration is limited to it`() {
        assertEquals(TrimRange(4_000_000L, duration), plan(start = 4_500_000L, end = 99_000_000L))
    }

    @Test
    fun `equal start and end is rejected`() {
        assertNull(plan(start = 3_000_000L, end = 3_000_000L))
    }

    @Test
    fun `an inverted range is rejected`() {
        assertNull(plan(start = 5_000_000L, end = 3_000_000L))
    }

    @Test
    fun `a start at or past the duration is rejected`() {
        assertNull(plan(start = duration, end = duration + 1_000_000L))
    }

    @Test
    fun `a single keyframe cuts from the start to the end of the video`() {
        assertEquals(TrimRange(0L, duration), plan(start = 1_000_000L, end = 3_000_000L, frames = listOf(0L)))
    }

    @Test
    fun `without keyframes the whole video is the only possible cut`() {
        assertEquals(TrimRange(0L, duration), plan(start = 1_000_000L, end = 3_000_000L, frames = emptyList()))
    }
}
