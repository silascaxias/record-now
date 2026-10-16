package com.silas.screenrecorder.service

internal object OverlayPlacement {
    /** Position along one axis that keeps a window of [size] fully inside a screen of [screenSize]. */
    fun keepOnScreen(
        x: Int,
        width: Int,
        screenWidth: Int,
    ): Int = x.coerceAtMost(screenWidth - width).coerceAtLeast(0)

    /**
     * Whether a window spanning [top] to [bottom] overlaps the status bar (down to
     * [statusBarEdge]) or the navigation bar (from [navigationBarEdge] up), the drag-to-close
     * zones at the top and bottom of the screen.
     */
    fun isInCloseZone(
        top: Int,
        bottom: Int,
        statusBarEdge: Int,
        navigationBarEdge: Int,
    ): Boolean = top <= statusBarEdge || bottom >= navigationBarEdge
}
