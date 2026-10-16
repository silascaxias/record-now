package com.silas.screenrecorder.recording

import kotlin.math.max
import kotlin.math.roundToInt

data class CaptureSize(val width: Int, val height: Int)

object CaptureSizeCalculator {
    private const val MIN_SIDE = 2

    /** Scales the display down to [quality]'s limit; H.264 needs even dimensions. */
    fun calculate(
        displayWidth: Int,
        displayHeight: Int,
        quality: VideoQuality,
    ): CaptureSize {
        val longest = max(displayWidth, displayHeight)
        val limit = quality.maxSide ?: longest

        var width = displayWidth
        var height = displayHeight
        if (longest > limit) {
            val scale = limit / longest.toFloat()
            width = (width * scale).roundToInt()
            height = (height * scale).roundToInt()
        }
        return CaptureSize(
            width = max(width - width % 2, MIN_SIDE),
            height = max(height - height % 2, MIN_SIDE),
        )
    }
}
