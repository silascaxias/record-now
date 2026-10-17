package com.silas.screenrecorder.ui.home

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.silas.screenrecorder.R
import com.silas.screenrecorder.recording.AudioMode
import com.silas.screenrecorder.recording.OutputRoute
import com.silas.screenrecorder.service.RecordingState
import com.silas.screenrecorder.service.RecordingStateHolder
import com.silas.screenrecorder.service.ScreenRecordService

/**
 * Walks through everything that must be granted before recording: microphone, overlay and
 * the system's screen-capture consent, then starts the service. The options are read when
 * each step runs, and [onNotStarted] is called whenever the flow ends without recording.
 * Must be created while the activity is being constructed, because result launchers cannot
 * be registered later.
 */
class RecordingStarter(
    private val activity: ComponentActivity,
    private val currentOptions: () -> RecordingOptions,
    private val onNotStarted: () -> Unit = {},
) {
    /** Set while the dialog that asks for headphones is to be shown; [dismissHeadphonesDialog] ends it. */
    var headphonesDialogVisible by mutableStateOf(false)
        private set

    private val audioPermission =
        activity.registerForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) { granted ->
            if (granted) {
                start()
            } else {
                toast(R.string.toast_audio_needs_microphone, Toast.LENGTH_LONG)
                onNotStarted()
            }
        }

    private val screenCapture =
        activity.registerForActivityResult(
            ActivityResultContracts.StartActivityForResult(),
            ::onCaptureResult,
        )

    fun start() {
        val options = currentOptions()
        if (RecordingStateHolder.state.value != RecordingState.Idle) {
            toast(R.string.toast_already_recording, Toast.LENGTH_SHORT)
            onNotStarted()
            return
        }
        if (options.audioMode != AudioMode.NONE && !hasMicrophonePermission()) {
            audioPermission.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        if (options.audioMode == AudioMode.MIC && !OutputRoute.mediaAvoidsSpeaker(activity)) {
            headphonesDialogVisible = true
            return
        }
        if (options.overlayVisible && !Settings.canDrawOverlays(activity)) {
            toast(R.string.toast_overlay_permission, Toast.LENGTH_LONG)
            activity.startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:${activity.packageName}".toUri()),
            )
            onNotStarted()
            return
        }
        screenCapture.launch(captureConsentIntent())
    }

    fun dismissHeadphonesDialog() {
        headphonesDialogVisible = false
        onNotStarted()
    }

    fun stop() {
        activity.startService(ScreenRecordService.command(activity, ScreenRecordService.ACTION_STOP))
    }

    private fun onCaptureResult(result: ActivityResult) {
        val data = result.data
        if (result.resultCode != Activity.RESULT_OK || data == null) {
            toast(R.string.toast_capture_denied, Toast.LENGTH_SHORT)
            onNotStarted()
            return
        }
        val options = currentOptions()
        val intent =
            ScreenRecordService.startIntent(
                context = activity,
                resultCode = result.resultCode,
                resultData = data,
                quality = options.quality,
                audioMode = options.audioMode,
                showOverlay = options.overlayVisible,
            )
        ContextCompat.startForegroundService(activity, intent)
        // The recording runs in the service; leaving the app shows the screen the user wants to record.
        activity.finish()
    }

    private fun captureConsentIntent(): Intent {
        val manager = activity.getSystemService(MediaProjectionManager::class.java)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val config =
                if (currentOptions().chooseContent) {
                    MediaProjectionConfig.createConfigForUserChoice()
                } else {
                    MediaProjectionConfig.createConfigForDefaultDisplay()
                }
            manager.createScreenCaptureIntent(config)
        } else {
            manager.createScreenCaptureIntent()
        }
    }

    private fun hasMicrophonePermission() =
        activity.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun toast(
        @StringRes message: Int,
        duration: Int,
    ) = Toast.makeText(activity, message, duration).show()
}
