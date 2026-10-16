package com.silas.screenrecorder.ui.gallery

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.silas.screenrecorder.R
import com.silas.screenrecorder.data.Recording
import com.silas.screenrecorder.data.RecordingsRepository
import com.silas.screenrecorder.data.contentUri
import com.silas.screenrecorder.recording.VideoTrimmer
import com.silas.screenrecorder.ui.theme.SettingsTheme

class TrimActivity : ComponentActivity() {
    private val recording by lazy {
        Recording(
            id = intent.getStringExtra(EXTRA_ID).orEmpty(),
            name = intent.getStringExtra(EXTRA_NAME).orEmpty(),
            lastModified = 0,
            sizeBytes = 0,
        )
    }

    private val viewModel: TrimViewModel by viewModels {
        viewModelFactory {
            initializer {
                TrimViewModel(
                    recording,
                    RecordingsRepository.create(applicationContext),
                    VideoTrimmer(applicationContext),
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SettingsTheme {
                val state by viewModel.uiState.collectAsState()
                LaunchedEffect(state.result) { state.result?.let(::onResult) }
                TrimScreen(
                    state = state,
                    videoUri = recording.contentUri(),
                    title = recording.name,
                    onRangeChange = viewModel::onRangeChange,
                    onSave = viewModel::save,
                    onBack = ::finish,
                )
            }
        }
    }

    private fun onResult(result: TrimResult) {
        viewModel.onResultShown()
        when (result) {
            is TrimResult.Saved -> {
                Toast.makeText(this, getString(R.string.trim_saved, result.name), Toast.LENGTH_LONG).show()
                finish()
            }
            TrimResult.Failed -> Toast.makeText(this, R.string.trim_failed, Toast.LENGTH_LONG).show()
            TrimResult.TooShort -> Toast.makeText(this, R.string.trim_too_short, Toast.LENGTH_LONG).show()
        }
    }

    companion object {
        private const val EXTRA_ID = "recording_id"
        private const val EXTRA_NAME = "recording_name"

        fun intent(
            context: Context,
            recording: Recording,
        ): Intent =
            Intent(context, TrimActivity::class.java)
                .putExtra(EXTRA_ID, recording.id)
                .putExtra(EXTRA_NAME, recording.name)
    }
}

internal fun Context.trimRecording(recording: Recording) = startActivity(TrimActivity.intent(this, recording))
