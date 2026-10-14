package com.silas.screenrecorder.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.WindowManager
import android.widget.Toast
import com.silas.screenrecorder.R
import com.silas.screenrecorder.data.RecordingMetadata
import com.silas.screenrecorder.data.RecordingsRepository
import com.silas.screenrecorder.recording.AudioMode
import com.silas.screenrecorder.recording.CaptureSizeCalculator
import com.silas.screenrecorder.recording.RecorderEngine
import com.silas.screenrecorder.recording.RecordingConfig
import com.silas.screenrecorder.recording.VideoQuality
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File

class ScreenRecordService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val notifications by lazy { RecordingNotifications(this) }
    private val recordings by lazy { RecordingsRepository.create(this) }

    private var engine: RecorderEngine? = null
    private var overlay: OverlayControls? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startRecording(intent)
            ACTION_STOP -> engine?.requestStop()
            ACTION_PAUSE -> setPaused(true)
            ACTION_RESUME -> setPaused(false)
        }
        return START_NOT_STICKY
    }

    private fun startRecording(intent: Intent) {
        if (RecordingStateHolder.state.value != RecordingState.Idle) return
        notifications.ensureChannel()
        val audioMode = intent.getStringExtra(EXTRA_AUDIO_MODE)?.let(AudioMode::valueOf) ?: AudioMode.NONE
        beginForeground(audioMode)

        val token = intent.captureToken()
        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
        if (token == null || resultCode == 0) {
            failStart(getString(R.string.error_missing_consent))
            return
        }

        val manager = getSystemService(MediaProjectionManager::class.java)
        val projection = manager.getMediaProjection(resultCode, token)
        if (projection == null) {
            failStart(getString(R.string.error_projection_denied))
            return
        }

        val quality = intent.getStringExtra(EXTRA_QUALITY)?.let(VideoQuality::valueOf) ?: VideoQuality.P720
        val display = realDisplaySize()
        val output = recordings.newOutputFile()
        val recorder = RecorderEngine(
            context = this,
            projection = projection,
            config = RecordingConfig(
                output = output,
                size = CaptureSizeCalculator.calculate(display.widthPixels, display.heightPixels, quality),
                densityDpi = resources.displayMetrics.densityDpi,
                bitrate = quality.bitrate,
                audioMode = audioMode,
            ),
        )
        try {
            recorder.start()
            recordings.writeMetadata(output, RecordingMetadata(quality, audioMode))
            engine = recorder
            RecordingStateHolder.update(RecordingState.Recording)
            if (intent.getBooleanExtra(EXTRA_OVERLAY, false) && Settings.canDrawOverlays(this)) {
                overlay = OverlayControls(
                    context = this,
                    onTogglePause = { setPaused(RecordingStateHolder.state.value != RecordingState.Paused) },
                    onStop = { engine?.requestStop() },
                ).also { it.show() }
            }
            notifications.update(paused = false)
            encodeInBackground(recorder, output)
        } catch (error: Throwable) {
            recorder.abortStart()
            engine = null
            overlay?.hide()
            overlay = null
            discard(output)
            failStart(getString(R.string.toast_start_failed, error.userMessage(this)))
        }
    }

    /** Started undispatched so the encoder loop is entered before anything can cancel the scope. */
    private fun encodeInBackground(recorder: RecorderEngine, output: File) {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            val failure = try {
                recorder.encode()
                null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                error
            }
            onFinished(output, failure)
        }
    }

    private fun setPaused(value: Boolean) {
        val recorder = engine ?: return
        recorder.setPaused(value)
        RecordingStateHolder.update(if (value) RecordingState.Paused else RecordingState.Recording)
        notifications.update(paused = value)
        overlay?.setPaused(value)
    }

    private fun beginForeground(audioMode: AudioMode) {
        val notification = notifications.build(paused = false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            var types = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            if (audioMode != AudioMode.NONE && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            }
            startForeground(RecordingNotifications.NOTIFICATION_ID, notification, types)
        } else {
            startForeground(RecordingNotifications.NOTIFICATION_ID, notification)
        }
    }

    private fun failStart(message: String) {
        RecordingStateHolder.update(RecordingState.Idle)
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        removeForeground()
        stopSelf()
    }

    private fun onFinished(output: File, error: Throwable?) {
        engine = null
        RecordingStateHolder.update(RecordingState.Idle)
        overlay?.hide()
        overlay = null
        val message = if (error != null || !output.exists() || output.length() == 0L) {
            discard(output)
            if (error == null) {
                getString(R.string.toast_recording_failed)
            } else {
                getString(R.string.toast_recording_failed_reason, error.userMessage(this))
            }
        } else {
            getString(R.string.toast_recording_saved, output.name)
        }
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        removeForeground()
        stopSelf()
    }

    /** Removes a failed recording together with its metadata. */
    private fun discard(output: File) {
        output.delete()
        RecordingMetadata.fileFor(output).delete()
    }

    @Suppress("DEPRECATION")
    private fun removeForeground() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            stopForeground(true)
        }
    }

    @Suppress("DEPRECATION")
    private fun realDisplaySize(): DisplayMetrics {
        val metrics = DisplayMetrics()
        getSystemService(WindowManager::class.java).defaultDisplay.getRealMetrics(metrics)
        return metrics
    }

    @Suppress("DEPRECATION")
    private fun Intent.captureToken(): Intent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            getParcelableExtra(EXTRA_RESULT_DATA)
        }

    override fun onDestroy() {
        engine?.requestStop()
        overlay?.hide()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.silas.screenrecorder.START"
        const val ACTION_STOP = "com.silas.screenrecorder.STOP"
        const val ACTION_PAUSE = "com.silas.screenrecorder.PAUSE"
        const val ACTION_RESUME = "com.silas.screenrecorder.RESUME"
        private const val EXTRA_RESULT_CODE = "resultCode"
        private const val EXTRA_RESULT_DATA = "resultData"
        private const val EXTRA_QUALITY = "quality"
        private const val EXTRA_AUDIO_MODE = "audioMode"
        private const val EXTRA_OVERLAY = "overlay"

        @JvmStatic
        fun command(context: Context, action: String): Intent =
            Intent(context, ScreenRecordService::class.java).setAction(action)

        @JvmStatic
        fun startIntent(
            context: Context,
            resultCode: Int,
            resultData: Intent,
            quality: VideoQuality,
            audioMode: AudioMode,
            showOverlay: Boolean,
        ): Intent = command(context, ACTION_START)
            .putExtra(EXTRA_RESULT_CODE, resultCode)
            .putExtra(EXTRA_RESULT_DATA, resultData)
            .putExtra(EXTRA_QUALITY, quality.name)
            .putExtra(EXTRA_AUDIO_MODE, audioMode.name)
            .putExtra(EXTRA_OVERLAY, showOverlay)
    }
}
