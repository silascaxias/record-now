package com.silas.screenrecorder.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.WindowManager
import android.widget.Toast
import com.silas.screenrecorder.R
import com.silas.screenrecorder.data.PublishOutcome
import com.silas.screenrecorder.data.RecordingMetadata
import com.silas.screenrecorder.data.RecordingsRepository
import com.silas.screenrecorder.data.SettingsRepository
import com.silas.screenrecorder.recording.AudioMode
import com.silas.screenrecorder.recording.CaptureSizeCalculator
import com.silas.screenrecorder.recording.RecorderEngine
import com.silas.screenrecorder.recording.RecordingConfig
import com.silas.screenrecorder.recording.VideoQuality
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class ScreenRecordService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val notifications by lazy { RecordingNotifications(this) }
    private val recordings by lazy { RecordingsRepository.create(this) }

    private val settings by lazy { SettingsRepository.create(this) }

    private val autoStop by lazy {
        AutoStopWatcher(
            scope = scope,
            settings = { settings.settings.first() },
            freeBytes = { recordings.storage()?.freeBytes },
            onReason = ::stopAutomatically,
        )
    }

    private val headphoneGuard by lazy { HeadphoneGuard(this, onSpeaker = ::stopBecauseHeadphonesCameOff) }
    private val volumeLimiter by lazy { VolumeLimiter(this) }

    private var engine: RecorderEngine? = null

    /** Between the user's consent and the first frame, while a countdown may be running. */
    private var startJob: Job? = null
    private var pendingProjection: MediaProjection? = null
    private var countdownOverlay: CountdownOverlay? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        when (intent?.action) {
            ACTION_START -> startRecording(intent)
            ACTION_STOP -> stopOrCancel()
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

        val request =
            StartRequest(
                projection = projection,
                quality = intent.getStringExtra(EXTRA_QUALITY)?.let(VideoQuality::valueOf) ?: VideoQuality.P720,
                audioMode = audioMode,
                showOverlay = intent.getBooleanExtra(EXTRA_OVERLAY, false) && Settings.canDrawOverlays(this),
            )
        pendingProjection = projection
        RecordingStateHolder.updateOverlayRequested(request.showOverlay)
        RecordingStateHolder.update(RecordingState.Starting)
        startJob =
            scope.launch {
                showCountdown(settings.settings.first().countdownSeconds)
                // Give the countdown number and the floating bubble a moment to leave before the capture begins.
                delay(OVERLAY_GONE_DELAY_MS)
                pendingProjection = null
                beginEngine(request)
            }
    }

    private class StartRequest(
        val projection: MediaProjection,
        val quality: VideoQuality,
        val audioMode: AudioMode,
        val showOverlay: Boolean,
    )

    /** Shows the seconds as a big number when the overlay permission allows it, else in the notification. */
    private suspend fun showCountdown(seconds: Int) {
        if (seconds <= 0) return
        val numbers =
            if (Settings.canDrawOverlays(this)) {
                CountdownOverlay(this).also {
                    it.show()
                    countdownOverlay = it
                }
            } else {
                null
            }
        try {
            runCountdown(seconds) { remaining ->
                numbers?.setNumber(remaining)
                notifications.updateCountdown(remaining)
            }
        } finally {
            numbers?.hide()
            countdownOverlay = null
        }
    }

    private suspend fun beginEngine(request: StartRequest) {
        val display = realDisplaySize()
        val output = recordings.newTemporaryFile()
        val recorder =
            RecorderEngine(
                context = this,
                projection = request.projection,
                config =
                    RecordingConfig(
                        output = output,
                        size =
                            CaptureSizeCalculator.calculate(
                                display.widthPixels,
                                display.heightPixels,
                                request.quality,
                            ),
                        densityDpi = resources.displayMetrics.densityDpi,
                        bitrate = request.quality.bitrate,
                        audioMode = request.audioMode,
                    ),
            )
        try {
            recorder.start()
            engine = recorder
            RecordingStateHolder.update(RecordingState.Recording)
            notifications.update(paused = false)
            autoStop.start()
            if (request.audioMode == AudioMode.MIC) headphoneGuard.start()
            if (request.audioMode == AudioMode.MIC || request.audioMode == AudioMode.BOTH) volumeLimiter.start()
            encodeInBackground(recorder, output, RecordingMetadata(request.quality, request.audioMode))
        } catch (error: Throwable) {
            recorder.abortStart()
            engine = null
            discard(output)
            failStart(getString(R.string.toast_start_failed, error.userMessage(this)))
        }
    }

    /** Stops a recording, or gives up on one that has not started yet. */
    private fun stopOrCancel() {
        if (RecordingStateHolder.state.value == RecordingState.Starting) {
            cancelPendingStart()
        } else {
            engine?.requestStop()
        }
    }

    private fun cancelPendingStart() {
        startJob?.cancel()
        startJob = null
        countdownOverlay?.hide()
        countdownOverlay = null
        pendingProjection?.stop()
        pendingProjection = null
        RecordingStateHolder.update(RecordingState.Idle)
        removeForeground()
        stopSelf()
    }

    /** Started undispatched so the encoder loop is entered before anything can cancel the scope. */
    private fun encodeInBackground(
        recorder: RecorderEngine,
        output: File,
        metadata: RecordingMetadata,
    ) {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            val failure =
                try {
                    recorder.encode()
                    null
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Throwable) {
                    error
                }
            onFinished(output, metadata, failure)
        }
    }

    private fun setPaused(value: Boolean) {
        val recorder = engine ?: return
        recorder.setPaused(value)
        autoStop.setPaused(value)
        RecordingStateHolder.update(if (value) RecordingState.Paused else RecordingState.Recording)
        notifications.update(paused = value)
    }

    private fun stopAutomatically(reason: AutoStopReason) {
        val message =
            when (reason) {
                AutoStopReason.TimeLimit -> R.string.auto_stop_time_limit_reached
                AutoStopReason.LowStorage -> R.string.auto_stop_low_storage
            }
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        engine?.requestStop()
    }

    /** Without headphones the microphone would pick up the sound of the app, so the recording ends and is kept. */
    private fun stopBecauseHeadphonesCameOff() {
        Toast.makeText(this, R.string.toast_headphones_removed, Toast.LENGTH_LONG).show()
        engine?.requestStop()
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

    private fun onFinished(
        output: File,
        metadata: RecordingMetadata,
        error: Throwable?,
    ) {
        engine = null
        autoStop.stop()
        headphoneGuard.stop()
        volumeLimiter.stop()
        if (error != null || !output.exists() || output.length() == 0L) {
            discard(output)
            val message =
                if (error == null) {
                    getString(R.string.toast_recording_failed)
                } else {
                    getString(R.string.toast_recording_failed_reason, error.userMessage(this))
                }
            finish(message)
            return
        }
        RecordingStateHolder.update(RecordingState.Saving)
        notifications.updateSaving()
        scope.launch {
            // Let the copy finish even if the service is being torn down: the file is the whole recording.
            val outcome = withContext(NonCancellable) { recordings.publish(output, metadata) }
            when (outcome) {
                is PublishOutcome.Saved ->
                    finish(getString(R.string.toast_recording_saved, outcome.name), savedName = outcome.name)
                is PublishOutcome.SavedInDefaultFolder ->
                    finish(getString(R.string.toast_saved_in_default_folder, outcome.name), savedName = outcome.name)
                PublishOutcome.NotSaved -> finish(getString(R.string.toast_not_saved))
            }
        }
    }

    /**
     * A stored recording is announced in a card over the screen; without the permission to draw there, in a
     * notification that offers to delete it; when the notifications are off a
     * toast does the job, so the user always learns the outcome.
     */
    private fun finish(
        message: String,
        savedName: String? = null,
    ) {
        RecordingStateHolder.update(RecordingState.Idle)
        if (savedName != null && Settings.canDrawOverlays(this)) {
            val app = applicationContext
            RecordingResultCard.show(app, savedName) { announce(app, savedName, message) }
        } else {
            announce(applicationContext, savedName, message)
        }
        removeForeground()
        stopSelf()
    }

    /** The notification that offers to delete a stored recording, or a toast when it cannot be shown. */
    private fun announce(
        context: Context,
        savedName: String?,
        message: String,
    ) {
        val announced = savedName != null && RecordingResultNotification(context).post(savedName, message)
        if (!announced) Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }

    /** Removes a recording that failed; its metadata is only written when it is stored. */
    private fun discard(output: File) {
        output.delete()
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
        autoStop.stop()
        headphoneGuard.stop()
        volumeLimiter.stop()
        engine?.requestStop()
        countdownOverlay?.hide()
        pendingProjection?.stop()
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
        private const val OVERLAY_GONE_DELAY_MS = 250L

        @JvmStatic
        fun command(
            context: Context,
            action: String,
        ): Intent = Intent(context, ScreenRecordService::class.java).setAction(action)

        @JvmStatic
        fun startIntent(
            context: Context,
            resultCode: Int,
            resultData: Intent,
            quality: VideoQuality,
            audioMode: AudioMode,
            showOverlay: Boolean,
        ): Intent =
            command(context, ACTION_START)
                .putExtra(EXTRA_RESULT_CODE, resultCode)
                .putExtra(EXTRA_RESULT_DATA, resultData)
                .putExtra(EXTRA_QUALITY, quality.name)
                .putExtra(EXTRA_AUDIO_MODE, audioMode.name)
                .putExtra(EXTRA_OVERLAY, showOverlay)
    }
}
