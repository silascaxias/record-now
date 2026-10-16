package com.silas.screenrecorder.ui.gallery

import com.silas.screenrecorder.data.Recording
import org.junit.Assert.assertEquals
import org.junit.Test

class RecordingListTest {
    private fun recording(
        name: String,
        modified: Long = 0,
        size: Long = 0,
    ) = Recording(id = name, name = name, lastModified = modified, sizeBytes = size)

    @Test
    fun `durations under an hour are shown as minutes and seconds with leading zeros`() {
        assertEquals("00:00", formatDuration(0))
        assertEquals("00:07", formatDuration(7_400))
        assertEquals("02:14", formatDuration(134_000))
        assertEquals("12:36", formatDuration(756_000))
    }

    @Test
    fun `durations of an hour or more include the hours`() {
        assertEquals("1:00:00", formatDuration(3_600_000))
        assertEquals("1:02:03", formatDuration(3_723_000))
    }

    @Test
    fun `a blank query keeps every recording`() {
        val all = listOf(recording("a.mp4"), recording("b.mp4"))

        assertEquals(all, all.search("   "))
    }

    @Test
    fun `search ignores case and accents`() {
        val all = listOf(recording("Gravação_2026-10-14.mp4"), recording("outro.mp4"))

        assertEquals(listOf("Gravação_2026-10-14.mp4"), all.search("GRAVACAO").map { it.name })
        assertEquals(listOf("Gravação_2026-10-14.mp4"), all.search("gravação_2026").map { it.name })
    }

    @Test
    fun `search matches anywhere in the name`() {
        val all = listOf(recording("Gravação_2026-10-14_15-32-21.mp4"), recording("Gravação_2026-10-13.mp4"))

        assertEquals(listOf("Gravação_2026-10-14_15-32-21.mp4"), all.search("15-32").map { it.name })
    }

    @Test
    fun `sorting by date puts the newest or the oldest first`() {
        val all = listOf(recording("b", modified = 2), recording("c", modified = 3), recording("a", modified = 1))

        assertEquals(listOf("c", "b", "a"), all.sortedWith(RecordingSort.Newest).map { it.name })
        assertEquals(listOf("a", "b", "c"), all.sortedWith(RecordingSort.Oldest).map { it.name })
    }

    @Test
    fun `sorting by size puts the largest or the smallest first`() {
        val all = listOf(recording("m", size = 20), recording("l", size = 30), recording("s", size = 10))

        assertEquals(listOf("l", "m", "s"), all.sortedWith(RecordingSort.Largest).map { it.name })
        assertEquals(listOf("s", "m", "l"), all.sortedWith(RecordingSort.Smallest).map { it.name })
    }
}
