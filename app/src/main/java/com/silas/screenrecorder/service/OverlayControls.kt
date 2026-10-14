package com.silas.screenrecorder.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.LinearLayout
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.silas.screenrecorder.R
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Draggable floating control drawn over other apps. Collapsed it is a single handle that
 * shows the recording state; tapping it expands pause/resume and stop beside it.
 */
internal class OverlayControls(
    private val context: Context,
    private val onTogglePause: () -> Unit,
    private val onStop: () -> Unit,
) {
    private val manager = context.getSystemService(WindowManager::class.java)
    private val density = context.resources.displayMetrics.density

    private val handle = circleButton(R.drawable.ic_overlay_record, R.string.overlay_controls_description)
    private val pauseButton = circleButton(R.drawable.ic_overlay_pause, R.string.overlay_pause_description)
    private val stopButton = circleButton(R.drawable.ic_overlay_stop, R.string.overlay_stop_description)

    private val root = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        addView(handle)
        addView(pauseButton, spacedParams())
        addView(stopButton, spacedParams())
    }

    @Suppress("DEPRECATION")
    private val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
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

    private var expanded = false
    private var startX = 0
    private var startY = 0
    private var touchX = 0f
    private var touchY = 0f
    private var moved = false

    init {
        setExpanded(false)
        handle.setOnClickListener { toggleExpanded() }
        handle.setOnTouchListener(::dragHandle)
        pauseButton.setOnClickListener {
            collapse()
            onTogglePause()
        }
        stopButton.setOnClickListener { onStop() }
    }

    fun show() = manager.addView(root, params)

    fun hide() {
        runCatching { manager.removeView(root) }
    }

    fun setPaused(paused: Boolean) {
        handle.setImageResource(if (paused) R.drawable.ic_overlay_pause else R.drawable.ic_overlay_record)
        pauseButton.setImageResource(if (paused) R.drawable.ic_overlay_play else R.drawable.ic_overlay_pause)
        pauseButton.contentDescription = context.getString(
            if (paused) R.string.overlay_resume_description else R.string.overlay_pause_description,
        )
    }

    private fun toggleExpanded() = if (expanded) collapse() else expand()

    private fun expand() {
        setExpanded(true)
        val width = dp(EXPANDED_WIDTH_DP)
        params.x = OverlayPlacement.keepOnScreen(params.x, width, context.resources.displayMetrics.widthPixels)
        manager.updateViewLayout(root, params)
    }

    private fun collapse() {
        setExpanded(false)
        manager.updateViewLayout(root, params)
    }

    private fun setExpanded(value: Boolean) {
        expanded = value
        val visibility = if (value) View.VISIBLE else View.GONE
        pauseButton.visibility = visibility
        stopButton.visibility = visibility
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun dragHandle(view: View, event: MotionEvent): Boolean = when (event.actionMasked) {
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
            manager.updateViewLayout(root, params)
            true
        }
        MotionEvent.ACTION_UP -> {
            if (!moved) view.performClick()
            true
        }
        else -> false
    }

    private fun circleButton(@DrawableRes icon: Int, @StringRes description: Int) = ImageButton(context).apply {
        setImageResource(icon)
        background = context.getDrawable(R.drawable.overlay_circle)
        scaleType = android.widget.ImageView.ScaleType.CENTER
        contentDescription = context.getString(description)
        layoutParams = LinearLayout.LayoutParams(dp(BUTTON_SIZE_DP), dp(BUTTON_SIZE_DP))
    }

    private fun spacedParams() = LinearLayout.LayoutParams(dp(BUTTON_SIZE_DP), dp(BUTTON_SIZE_DP)).apply {
        marginStart = dp(GAP_DP)
    }

    private fun dp(value: Int) = (value * density).roundToInt()

    private companion object {
        const val BUTTON_SIZE_DP = 52
        const val GAP_DP = 8
        const val EXPANDED_WIDTH_DP = BUTTON_SIZE_DP * 3 + GAP_DP * 2
        const val START_MARGIN_DP = 16
        const val TOP_MARGIN_DP = 120
        const val DRAG_SLOP_DP = 4
    }
}
