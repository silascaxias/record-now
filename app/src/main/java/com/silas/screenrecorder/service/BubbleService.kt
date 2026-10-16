package com.silas.screenrecorder.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.silas.screenrecorder.MainActivity
import com.silas.screenrecorder.ui.home.RecordingLauncherActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Owns the floating bubble for as long as the app is "open": it lets the user start a recording
 * from anywhere and follows the recording state to decide what the bubble shows.
 */
class BubbleService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val notification by lazy { BubbleNotification(this) }
    private val vibrator by lazy { OverlayVibrator(this) }

    private var bubble: OverlayControls? = null
    private var appScreens: AppScreens? = null
    private var announced = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        when (intent?.action) {
            ACTION_CLOSE -> close()
            else -> open()
        }
        return START_NOT_STICKY
    }

    private fun open() {
        beginForeground()
        if (bubble != null) return
        bubble =
            OverlayControls(
                context = this,
                actions =
                    OverlayActions(
                        onRecord = { startActivity(RecordingLauncherActivity.intent(this)) },
                        onOpenSettings = { startActivity(MainActivity.homeIntent(this)) },
                        onTogglePause = ::togglePause,
                        onStop = { sendToRecorder(ScreenRecordService.ACTION_STOP) },
                        onClose = ::close,
                    ),
            )
        val screens = AppScreens(application).also { it.register() }
        appScreens = screens
        scope.launch {
            combine(
                RecordingStateHolder.state,
                RecordingStateHolder.overlayRequested,
                screens.isOpen,
                BubblePolicy::modeFor,
            )
                .distinctUntilChanged()
                .collect(::render)
        }
    }

    private fun render(mode: BubbleMode) {
        val controls = bubble ?: return
        when (mode) {
            BubbleMode.Hidden -> controls.hide()
            is BubbleMode.Visible -> {
                controls.setState(mode.state)
                controls.show()
                announce()
            }
        }
    }

    /** One long vibration the first time the bubble appears, so the user knows the app is ready. */
    private fun announce() {
        if (announced) return
        announced = true
        vibrator.confirmShown()
    }

    private fun togglePause() {
        val resume = RecordingStateHolder.state.value == RecordingState.Paused
        sendToRecorder(if (resume) ScreenRecordService.ACTION_RESUME else ScreenRecordService.ACTION_PAUSE)
    }

    private fun sendToRecorder(action: String) {
        startService(ScreenRecordService.command(this, action))
    }

    private fun beginForeground() {
        notification.ensureChannel()
        val built = notification.build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(BubbleNotification.NOTIFICATION_ID, built, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(BubbleNotification.NOTIFICATION_ID, built)
        }
    }

    private fun close() {
        bubble?.hide()
        bubble = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        bubble?.keepOnScreen()
    }

    override fun onDestroy() {
        bubble?.hide()
        appScreens?.unregister()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_CLOSE = "com.silas.screenrecorder.CLOSE_BUBBLE"

        fun command(
            context: Context,
            action: String,
        ): Intent = Intent(context, BubbleService::class.java).setAction(action)

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, BubbleService::class.java))
        }
    }
}
