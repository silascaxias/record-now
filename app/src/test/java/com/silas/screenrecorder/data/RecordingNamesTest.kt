package com.silas.screenrecorder.data

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.Calendar

class RecordingNamesTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun `a file name carries the date and the time`() {
        val calendar = Calendar.getInstance().apply { set(2026, Calendar.JANUARY, 2, 3, 4, 5) }

        assertEquals("Gravação_2026-01-02_03-04-05.mp4", RecordingNames.fileName(calendar.time))
    }

    @Test
    fun `a free name is kept`() {
        assertEquals("a.mp4", RecordingNames.unique(folder.root, "a.mp4"))
    }

    @Test
    fun `a taken name gets a number before the extension`() {
        File(folder.root, "a.mp4").writeText("x")
        File(folder.root, "a_1.mp4").writeText("x")

        assertEquals("a_2.mp4", RecordingNames.unique(folder.root, "a.mp4"))
    }
}
