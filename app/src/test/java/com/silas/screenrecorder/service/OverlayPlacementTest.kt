package com.silas.screenrecorder.service

import org.junit.Assert.assertEquals
import org.junit.Test

class OverlayPlacementTest {

    @Test
    fun `an expanded overlay that fits keeps its position`() {
        assertEquals(40, OverlayPlacement.keepOnScreen(x = 40, width = 300, screenWidth = 1080))
    }

    @Test
    fun `an expanded overlay that would cross the right edge is shifted left to fit`() {
        assertEquals(780, OverlayPlacement.keepOnScreen(x = 1000, width = 300, screenWidth = 1080))
    }

    @Test
    fun `an overlay dragged past the left edge is brought back to zero`() {
        assertEquals(0, OverlayPlacement.keepOnScreen(x = -50, width = 300, screenWidth = 1080))
    }

    @Test
    fun `an overlay wider than the screen sits at zero`() {
        assertEquals(0, OverlayPlacement.keepOnScreen(x = 10, width = 1200, screenWidth = 1080))
    }
}
