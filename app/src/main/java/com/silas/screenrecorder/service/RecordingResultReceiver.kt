package com.silas.screenrecorder.service

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.silas.screenrecorder.R
import com.silas.screenrecorder.data.RecordingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Handles the Delete button of the notification that follows a recording. */
class RecordingResultReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action != ACTION_DELETE) return
        val name = intent.getStringExtra(EXTRA_NAME) ?: return
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, 0)
        val appContext = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val deleted = deleteRecordingByName(appContext, name)
                appContext.getSystemService(NotificationManager::class.java).cancel(notificationId)
                val message = if (deleted) R.string.toast_recording_deleted else R.string.toast_delete_failed
                Toast.makeText(appContext, message, Toast.LENGTH_SHORT).show()
            } finally {
                pending.finish()
            }
        }
    }


    companion object {
        private const val ACTION_DELETE = "com.silas.screenrecorder.DELETE_RECORDING"
        private const val EXTRA_NAME = "recordingName"
        private const val EXTRA_NOTIFICATION_ID = "notificationId"

        fun deleteIntent(
            context: Context,
            name: String,
            notificationId: Int,
        ): Intent =
            Intent(context, RecordingResultReceiver::class.java)
                .setAction(ACTION_DELETE)
                .putExtra(EXTRA_NAME, name)
                .putExtra(EXTRA_NOTIFICATION_ID, notificationId)
    }
}

/** Deletes the recording with this [name] wherever it is stored; false when it is gone or could not be deleted. */
internal suspend fun deleteRecordingByName(
    context: Context,
    name: String,
): Boolean {
    val repository = RecordingsRepository.create(context)
    val recording = runCatching { repository.list() }.getOrNull()?.firstOrNull { it.name == name }
    return recording != null && repository.delete(recording)
}
