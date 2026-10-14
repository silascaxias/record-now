package com.silas.screenrecorder.service

internal object OverlayPlacement {
    /** Horizontal position that keeps a window of [width] fully inside a screen of [screenWidth]. */
    fun keepOnScreen(x: Int, width: Int, screenWidth: Int): Int =
        x.coerceAtMost(screenWidth - width).coerceAtLeast(0)
}
