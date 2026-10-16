package com.silas.screenrecorder.service

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Short taps and feedback for the floating bubble; a no-op on devices without a vibrator. */
internal class OverlayVibrator(context: Context) {
    private val vibrator = context.vibrator()

    /** Confirms the bubble just appeared. */
    fun confirmShown() = vibrate(SHOWN_DURATION_MS)

    /** Confirms the bubble just entered a drag-to-close zone. */
    fun confirmCloseZone() = vibrate(CLOSE_ZONE_DURATION_MS)

    private fun vibrate(durationMs: Long) {
        val vibrator = vibrator ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(durationMs)
        }
    }

    private fun Context.vibrator(): Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

    private companion object {
        const val SHOWN_DURATION_MS = 1_000L
        const val CLOSE_ZONE_DURATION_MS = 40L
    }
}
