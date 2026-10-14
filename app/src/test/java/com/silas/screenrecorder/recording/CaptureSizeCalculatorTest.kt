package com.silas.screenrecorder.recording

import org.junit.Assert.assertEquals
import org.junit.Test

class CaptureSizeCalculatorTest {

    @Test
    fun `720p scales the longest side down to 1280 and keeps the aspect ratio`() {
        val size = CaptureSizeCalculator.calculate(1080, 2400, VideoQuality.P720)

        assertEquals(CaptureSize(width = 576, height = 1280), size)
    }

    @Test
    fun `1080p scales a landscape screen down to 1920`() {
        val size = CaptureSizeCalculator.calculate(3200, 1440, VideoQuality.P1080)

        assertEquals(CaptureSize(width = 1920, height = 864), size)
    }

    @Test
    fun `native quality keeps the real display size`() {
        val size = CaptureSizeCalculator.calculate(1080, 2400, VideoQuality.NATIVE)

        assertEquals(CaptureSize(width = 1080, height = 2400), size)
    }

    @Test
    fun `a display already below the limit is not upscaled`() {
        val size = CaptureSizeCalculator.calculate(720, 1280, VideoQuality.P1080)

        assertEquals(CaptureSize(width = 720, height = 1280), size)
    }

    @Test
    fun `odd dimensions are rounded down to even values`() {
        val size = CaptureSizeCalculator.calculate(1081, 2401, VideoQuality.NATIVE)

        assertEquals(CaptureSize(width = 1080, height = 2400), size)
    }

    @Test
    fun `dimensions never drop below 2 pixels`() {
        val size = CaptureSizeCalculator.calculate(1, 1, VideoQuality.NATIVE)

        assertEquals(CaptureSize(width = 2, height = 2), size)
    }
}
