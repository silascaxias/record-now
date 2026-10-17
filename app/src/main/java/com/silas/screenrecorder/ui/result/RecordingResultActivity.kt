package com.silas.screenrecorder.ui.result

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import com.silas.screenrecorder.R
import com.silas.screenrecorder.data.RecordingsRepository
import com.silas.screenrecorder.ui.theme.SettingsTheme
import kotlinx.coroutines.launch

/** Transparent host for the dialog shown when a recording ends, over whatever app is in use. */
class RecordingResultActivity : ComponentActivity() {
    private val recordingName by lazy { intent.getStringExtra(EXTRA_NAME).orEmpty() }
    private val message by lazy { intent.getStringExtra(EXTRA_MESSAGE).orEmpty() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SettingsTheme {
                RecordingResultDialog(message = message, onSave = ::finish, onDelete = ::deleteRecording)
            }
        }
    }

    private fun deleteRecording() {
        lifecycleScope.launch {
            val repository = RecordingsRepository.create(applicationContext)
            val recording = runCatching { repository.list() }.getOrNull()?.firstOrNull { it.name == recordingName }
            val deleted = recording != null && repository.delete(recording)
            val result = if (deleted) R.string.toast_recording_deleted else R.string.toast_delete_failed
            Toast.makeText(applicationContext, result, Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    companion object {
        private const val EXTRA_NAME = "recordingName"
        private const val EXTRA_MESSAGE = "message"

        fun intent(
            context: Context,
            recordingName: String,
            message: String,
        ): Intent =
            Intent(context, RecordingResultActivity::class.java)
                .putExtra(EXTRA_NAME, recordingName)
                .putExtra(EXTRA_MESSAGE, message)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
