package com.silas.screenrecorder.recording

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VideoQualityTest {

    @Test
    fun `bitrates grow with quality`() {
        assertEquals(5_000_000, VideoQuality.P720.bitrate)
        assertEquals(8_000_000, VideoQuality.P1080.bitrate)
        assertEquals(12_000_000, VideoQuality.NATIVE.bitrate)
    }

    @Test
    fun `only the native quality has no side limit`() {
        assertEquals(1280, VideoQuality.P720.maxSide)
        assertEquals(1920, VideoQuality.P1080.maxSide)
        assertNull(VideoQuality.NATIVE.maxSide)
    }
}
