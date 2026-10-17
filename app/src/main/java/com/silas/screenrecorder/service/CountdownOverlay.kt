package com.silas.screenrecorder.service

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import java.text.NumberFormat

/**
 * The big number shown in the middle of the screen before recording starts. It is removed
 * before the capture begins, so it never ends up in the video.
 */
internal class CountdownOverlay(context: Context) {
    private val manager = context.getSystemService(WindowManager::class.java)
    private val density = context.resources.displayMetrics.density

    private val view =
        TextView(context).apply {
            textSize = NUMBER_SIZE_SP
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            // A dark disc keeps the number readable on both light and dark screens.
            background =
                GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(DISC_COLOR)
                }
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }

    @Suppress("DEPRECATION")
    private val params =
        WindowManager.LayoutParams(
            (DISC_SIZE_DP * density).toInt(),
            (DISC_SIZE_DP * density).toInt(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.CENTER }

    fun show() = manager.addView(view, params)

    fun setNumber(number: Int) {
        view.text = NumberFormat.getIntegerInstance().format(number)
    }

    fun hide() {
        runCatching { manager.removeView(view) }
    }

    private companion object {
        const val NUMBER_SIZE_SP = 96f
        const val DISC_SIZE_DP = 180
        val DISC_COLOR = Color.argb(176, 17, 24, 39)
    }
}
