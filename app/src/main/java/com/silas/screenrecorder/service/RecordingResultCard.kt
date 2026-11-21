package com.silas.screenrecorder.service

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.silas.screenrecorder.R
import com.silas.screenrecorder.data.Recording
import com.silas.screenrecorder.data.RecordingPreviewLoader
import com.silas.screenrecorder.data.RecordingsRepository
import com.silas.screenrecorder.ui.gallery.playIntent
import com.silas.screenrecorder.ui.gallery.sendToGooglePhotos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

/**
 * The card in the middle of the screen, over every app, that follows a stored recording: a picture of the video
 * with a close button on it, and Delete and View below. Only one is open at a time; a newer recording replaces it.
 * The card belongs to the app, not to the recording service, which ends right after the recording is stored.
 */
internal object RecordingResultCard {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var open: OpenCard? = null

    private class OpenCard(val manager: WindowManager, val view: View)

    /** Shows the card for the recording called [name]; [onUnavailable] runs when it cannot be shown. */
    fun show(
        context: Context,
        name: String,
        onUnavailable: () -> Unit,
    ) {
        val app = context.applicationContext
        scope.launch {
            val recording = runCatching { RecordingsRepository.create(app).list() }.getOrNull()?.firstOrNull { it.name == name }
            if (recording == null) {
                onUnavailable()
                return@launch
            }
            val thumbnail =
                withTimeoutOrNull(THUMBNAIL_TIMEOUT_MS) {
                    RecordingPreviewLoader(app, thumbnailWidthPx = THUMBNAIL_WIDTH_PX).load(recording).thumbnail
                }
            val shown = runCatching { display(app, recording, thumbnail) }.isSuccess
            if (!shown) onUnavailable()
        }
    }

    private fun display(
        context: Context,
        recording: Recording,
        thumbnail: android.graphics.Bitmap?,
    ) {
        close()
        val manager = context.getSystemService(WindowManager::class.java)
        val density = context.resources.displayMetrics.density
        fun dp(value: Int) = (value * density).roundToInt()

        val picture =
            ImageView(context).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                setBackgroundColor(PICTURE_BACKGROUND)
                setImageBitmap(thumbnail)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
        val closeButton =
            ImageButton(context).apply {
                setImageResource(R.drawable.ic_close)
                setColorFilter(Color.WHITE)
                contentDescription = context.getString(R.string.result_card_close)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(CLOSE_BACKGROUND)
                }
                setPadding(dp(8), dp(8), dp(8), dp(8))
                setOnClickListener { close() }
            }
        val previewArea =
            FrameLayout(context).apply {
                addView(picture, FrameLayout.LayoutParams(dp(CARD_WIDTH_DP), dp(CARD_WIDTH_DP)))
                addView(
                    closeButton,
                    FrameLayout.LayoutParams(dp(CLOSE_SIZE_DP), dp(CLOSE_SIZE_DP), Gravity.TOP or Gravity.END).apply {
                        setMargins(0, dp(10), dp(10), 0)
                    },
                )
            }

        val delete =
            actionButton(context, R.string.action_delete, DELETE_COLOR) {
                scope.launch {
                    val deleted = deleteRecordingByName(context, recording.name)
                    val message = if (deleted) R.string.toast_recording_deleted else R.string.toast_delete_failed
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                    close()
                }
            }
        val view =
            actionButton(context, R.string.result_card_view, Color.WHITE) {
                try {
                    context.startActivity(playIntent(recording).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(context, R.string.toast_no_player, Toast.LENGTH_LONG).show()
                }
                close()
            }
        val photos =
            actionButton(context, R.string.photos_send_short, Color.WHITE) {
                Toast.makeText(context, R.string.toast_photos_active_account, Toast.LENGTH_SHORT).show()
                context.sendToGooglePhotos(listOf(recording))
                close()
            }
        val actions =
            LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                for ((index, button) in listOf(delete, photos, view).withIndex()) {
                    if (index > 0) {
                        addView(
                            View(context).apply { setBackgroundColor(DIVIDER) },
                            LinearLayout.LayoutParams(dp(1), dp(ACTION_HEIGHT_DP)),
                        )
                    }
                    addView(button, LinearLayout.LayoutParams(0, dp(ACTION_HEIGHT_DP), 1f))
                }
            }

        val card =
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(CORNER_DP).toFloat()
                    setColor(CARD_BACKGROUND)
                }
                clipToOutline = true
                addView(previewArea)
                addView(actions)
            }

        manager.addView(card, layoutParams())
        open = OpenCard(manager, card)
    }

    private fun actionButton(
        context: Context,
        label: Int,
        color: Int,
        onClick: () -> Unit,
    ) = TextView(context).apply {
        setText(label)
        setTextColor(color)
        textSize = ACTION_TEXT_SP
        gravity = Gravity.CENTER
        isClickable = true
        setOnClickListener { onClick() }
    }

    @Suppress("DEPRECATION")
    private fun layoutParams() =
        WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_DIM_BEHIND,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.CENTER
            dimAmount = DIM_AMOUNT
        }

    fun close() {
        val card = open ?: return
        open = null
        runCatching { card.manager.removeView(card.view) }
    }

    private const val CARD_WIDTH_DP = 300
    private const val CLOSE_SIZE_DP = 36
    private const val ACTION_HEIGHT_DP = 56
    private const val CORNER_DP = 20
    private const val ACTION_TEXT_SP = 14f
    private const val DIM_AMOUNT = 0.5f
    private const val THUMBNAIL_WIDTH_PX = 900
    private const val THUMBNAIL_TIMEOUT_MS = 3_000L
    private val CARD_BACKGROUND = Color.rgb(17, 24, 39)
    private val PICTURE_BACKGROUND = Color.rgb(31, 41, 55)
    private val CLOSE_BACKGROUND = Color.argb(176, 0, 0, 0)
    private val DIVIDER = Color.argb(48, 255, 255, 255)
    private val DELETE_COLOR = Color.rgb(248, 113, 113)
}
