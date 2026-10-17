package com.silas.screenrecorder.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.silas.screenrecorder.R
import kotlin.math.abs
import kotlin.math.roundToInt

internal class OverlayActions(
    val onRecord: () -> Unit,
    val onOpenSettings: () -> Unit,
    val onTogglePause: () -> Unit,
    val onStop: () -> Unit,
    val onClose: () -> Unit,
)

/**
 * Draggable floating bubble drawn over other apps. Collapsed it is a single handle that shows the
 * recording state; tapping it expands two action slots beside it. While idle, dragging it onto the
 * status or navigation bar closes it.
 */
internal class OverlayControls(
    private val context: Context,
    private val actions: OverlayActions,
) {
    private val manager = context.getSystemService(WindowManager::class.java)
    private val density = context.resources.displayMetrics.density
    private val vibrator = OverlayVibrator(context)

    private val handle = circleButton(R.drawable.ic_overlay_record, R.string.overlay_controls_description)
    private val slotA = circleButton(R.drawable.ic_overlay_record, R.string.overlay_record_description)
    private val slotB = circleButton(R.drawable.ic_overlay_settings, R.string.overlay_settings_description)

    private val root =
        LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(handle)
            addView(slotA, spacedParams())
            addView(slotB, spacedParams())
        }

    @Suppress("DEPRECATION")
    private val params =
        WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(START_MARGIN_DP)
            y = dp(TOP_MARGIN_DP)
        }

    private var state = RecordingState.Idle

    @DrawableRes
    private var stateIcon = R.mipmap.ic_launcher_round
    private var expanded = false
    private var attached = false
    private var inCloseZone = false
    private var startX = 0
    private var startY = 0
    private var touchX = 0f
    private var touchY = 0f
    private var moved = false

    val isShown: Boolean get() = attached

    init {
        setExpanded(false)
        applyState()
        handle.setOnClickListener { toggleExpanded() }
        listenToDrags()
    }

    /** The handle is dragged and tapped; the tap goes through performClick in [dragHandle]. */
    @SuppressLint("ClickableViewAccessibility")
    private fun listenToDrags() = handle.setOnTouchListener(::dragHandle)

    fun show() {
        if (attached) return
        manager.addView(root, params)
        attached = true
    }

    fun hide() {
        runCatching { manager.removeView(root) }
        attached = false
    }

    fun setState(state: RecordingState) {
        this.state = state
        applyState()
        collapse()
    }

    fun keepOnScreen() {
        clampToDisplay()
        updateLayout()
    }

    private fun applyState() {
        when (state) {
            RecordingState.Recording -> bind(R.drawable.ic_overlay_pause, pauseSlot(), stopSlot())
            RecordingState.Paused -> bind(R.drawable.ic_overlay_play, resumeSlot(), stopSlot())
            else -> bind(R.mipmap.ic_launcher_round, recordSlot(), settingsSlot())
        }
    }

    private fun bind(
        @DrawableRes handleIcon: Int,
        first: Slot,
        second: Slot,
    ) {
        stateIcon = handleIcon
        refreshHandleIcon()
        first.applyTo(slotA)
        second.applyTo(slotB)
    }

    /**
     * The handle is the app's own icon between recordings and whenever the panel is open; only while
     * collapsed during a recording it shows the recording state, so the panel never repeats it.
     */
    private fun refreshHandleIcon() {
        val icon = if (expanded) R.mipmap.ic_launcher_round else stateIcon
        val isAppIcon = icon == R.mipmap.ic_launcher_round
        handle.setImageResource(icon)
        handle.setPadding(0, 0, 0, 0)
        handle.scaleType = if (isAppIcon) ImageView.ScaleType.CENTER_CROP else ImageView.ScaleType.CENTER
    }

    private fun recordSlot() =
        Slot(R.drawable.ic_overlay_record, R.string.overlay_record_description) {
            collapse()
            actions.onRecord()
        }

    private fun settingsSlot() =
        Slot(R.drawable.ic_overlay_settings, R.string.overlay_settings_description) {
            collapse()
            actions.onOpenSettings()
        }

    private fun pauseSlot() =
        Slot(R.drawable.ic_overlay_pause, R.string.overlay_pause_description) {
            collapse()
            actions.onTogglePause()
        }

    private fun resumeSlot() =
        Slot(R.drawable.ic_overlay_play, R.string.overlay_resume_description) {
            collapse()
            actions.onTogglePause()
        }

    private fun stopSlot() =
        Slot(R.drawable.ic_overlay_stop, R.string.overlay_stop_description) {
            actions.onStop()
        }

    private fun Slot.applyTo(button: ImageButton) {
        button.setImageResource(icon)
        button.contentDescription = context.getString(description)
        button.setOnClickListener { onClick() }
    }

    private fun toggleExpanded() = if (expanded) collapse() else expand()

    private fun expand() {
        setExpanded(true)
        clampToDisplay()
        updateLayout()
    }

    private fun collapse() {
        setExpanded(false)
        clampToDisplay()
        updateLayout()
    }

    private fun setExpanded(value: Boolean) {
        expanded = value
        val visibility = if (value) View.VISIBLE else View.GONE
        slotA.visibility = visibility
        slotB.visibility = visibility
        refreshHandleIcon()
    }

    private fun clampToDisplay() {
        val display = context.realDisplayMetrics()
        val width = if (expanded) dp(EXPANDED_WIDTH_DP) else dp(BUTTON_SIZE_DP)
        params.x = OverlayPlacement.keepOnScreen(params.x, width, display.widthPixels)
        params.y = OverlayPlacement.keepOnScreen(params.y, dp(BUTTON_SIZE_DP), display.heightPixels)
    }

    private fun updateLayout() {
        if (attached) manager.updateViewLayout(root, params)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun dragHandle(
        view: View,
        event: MotionEvent,
    ): Boolean =
        when (event.actionMasked) {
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
                clampToDisplay()
                updateLayout()
                updateCloseZone()
                true
            }
            MotionEvent.ACTION_UP -> {
                finishDrag(view)
                true
            }
            MotionEvent.ACTION_CANCEL -> {
                setCloseZone(false)
                true
            }
            else -> false
        }

    private fun finishDrag(view: View) {
        val closing = inCloseZone
        setCloseZone(false)
        when {
            closing -> actions.onClose()
            !moved -> view.performClick()
        }
    }

    private fun updateCloseZone() = setCloseZone(state == RecordingState.Idle && isOverSystemBar())

    private fun isOverSystemBar(): Boolean {
        val displayHeight = context.realDisplayMetrics().heightPixels
        return OverlayPlacement.isInCloseZone(
            top = params.y,
            bottom = params.y + dp(BUTTON_SIZE_DP),
            statusBarEdge = context.systemBarHeight("status_bar_height"),
            navigationBarEdge = displayHeight - context.systemBarHeight("navigation_bar_height"),
        )
    }

    private fun setCloseZone(value: Boolean) {
        if (value == inCloseZone) return
        inCloseZone = value
        val background = if (value) R.drawable.overlay_circle_close else R.drawable.overlay_circle
        handle.background = context.getDrawable(background)
        if (value) handle.setColorFilter(CLOSE_TINT, PorterDuff.Mode.SRC_ATOP) else handle.clearColorFilter()
        if (value) vibrator.confirmCloseZone()
    }

    private fun circleButton(
        @DrawableRes icon: Int,
        @StringRes description: Int,
    ) = ImageButton(context).apply {
        setImageResource(icon)
        background = context.getDrawable(R.drawable.overlay_circle)
        scaleType = ImageView.ScaleType.CENTER
        contentDescription = context.getString(description)
        layoutParams = LinearLayout.LayoutParams(dp(BUTTON_SIZE_DP), dp(BUTTON_SIZE_DP))
    }

    private fun spacedParams() =
        LinearLayout.LayoutParams(dp(BUTTON_SIZE_DP), dp(BUTTON_SIZE_DP)).apply {
            marginStart = dp(GAP_DP)
        }

    private fun dp(value: Int) = (value * density).roundToInt()

    private class Slot(
        @DrawableRes val icon: Int,
        @StringRes val description: Int,
        val onClick: () -> Unit,
    )

    private companion object {
        const val BUTTON_SIZE_DP = 52
        const val GAP_DP = 8
        const val CLOSE_TINT = 0x99DC2626.toInt()
        const val EXPANDED_WIDTH_DP = BUTTON_SIZE_DP * 3 + GAP_DP * 2
        const val START_MARGIN_DP = 16
        const val TOP_MARGIN_DP = 120
        const val DRAG_SLOP_DP = 4
    }
}
