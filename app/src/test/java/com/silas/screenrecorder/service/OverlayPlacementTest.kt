package com.silas.screenrecorder.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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

    @Test
    fun `an overlay away from both edges is not in the close zone`() {
        assertFalse(
            OverlayPlacement.isInCloseZone(top = 300, bottom = 380, statusBarEdge = 120, navigationBarEdge = 2200),
        )
    }

    @Test
    fun `an overlay reaching above the status bar edge is in the close zone`() {
        assertTrue(
            OverlayPlacement.isInCloseZone(top = 100, bottom = 180, statusBarEdge = 120, navigationBarEdge = 2200),
        )
    }

    @Test
    fun `an overlay reaching below the navigation bar edge is in the close zone`() {
        assertTrue(
            OverlayPlacement.isInCloseZone(top = 2150, bottom = 2230, statusBarEdge = 120, navigationBarEdge = 2200),
        )
    }
}
