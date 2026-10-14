package com.silas.screenrecorder.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import com.silas.screenrecorder.R
import kotlin.math.abs
import kotlin.math.roundToInt

/** Draggable floating stop button drawn over other apps. */
internal class OverlayStopButton(
    private val context: Context,
    private val onStop: () -> Unit,
) : View.OnTouchListener {
    private val manager = context.getSystemService(WindowManager::class.java)
    private val density = context.resources.displayMetrics.density

    private val view = Button(context).apply {
        text = STOP_SYMBOL
        textSize = TEXT_SIZE_SP
        contentDescription = context.getString(R.string.overlay_stop_description)
        setOnTouchListener(this@OverlayStopButton)
        setOnClickListener { onStop() }
    }

    @Suppress("DEPRECATION")
    private val params = WindowManager.LayoutParams(
        dp(BUTTON_SIZE_DP),
        dp(BUTTON_SIZE_DP),
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_PHONE
        },
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = dp(START_MARGIN_DP)
        y = dp(TOP_MARGIN_DP)
    }

    private var startX = 0
    private var startY = 0
    private var touchX = 0f
    private var touchY = 0f
    private var moved = false

    fun show() = manager.addView(view, params)

    fun hide() {
        runCatching { manager.removeView(view) }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouch(ignored: View, event: MotionEvent): Boolean = when (event.actionMasked) {
        MotionEvent.ACTION_DOWN -> {
            startX = params.x
            startY = params.y
            touchX = event.rawX
            touchY = event.rawY
            moved = false
            true
        }
        MotionEvent.ACTION_MOVE -> {
            val dx = (event.rawX - touchX).roundToInt()
            val dy = (event.rawY - touchY).roundToInt()
            moved = moved || abs(dx) > dp(DRAG_SLOP_DP) || abs(dy) > dp(DRAG_SLOP_DP)
            params.x = startX + dx
            params.y = startY + dy
            manager.updateViewLayout(view, params)
            true
        }
        MotionEvent.ACTION_UP -> {
            if (!moved) view.performClick()
            true
        }
        else -> false
    }

    private fun dp(value: Int) = (value * density).roundToInt()

    private companion object {
        const val STOP_SYMBOL = "■"
        const val TEXT_SIZE_SP = 22f
        const val BUTTON_SIZE_DP = 60
        const val START_MARGIN_DP = 16
        const val TOP_MARGIN_DP = 120
        const val DRAG_SLOP_DP = 4
    }
}
