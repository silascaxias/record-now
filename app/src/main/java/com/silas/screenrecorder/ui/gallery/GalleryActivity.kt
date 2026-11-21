package com.silas.screenrecorder.ui.gallery

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.silas.screenrecorder.data.RecordingPreviewLoader
import com.silas.screenrecorder.data.RecordingsRepository
import com.silas.screenrecorder.ui.settings.SettingsActivity
import com.silas.screenrecorder.ui.theme.SettingsTheme

class GalleryActivity : ComponentActivity() {
    private val viewModel: GalleryViewModel by viewModels {
        viewModelFactory {
            initializer {
                GalleryViewModel(
                    RecordingsRepository.create(applicationContext),
                    RecordingPreviewLoader(applicationContext),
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
                GalleryScreen(
                    state = state,
                    loadPreview = viewModel::preview,
                    onResume = viewModel::refresh,
                    onPlay = ::playRecording,
                    onTrim = ::trimRecording,
                    onShare = ::shareRecording,
                    onSendToPhotos = ::sendToGooglePhotos,
                    onDelete = viewModel::delete,
                    onToggleSelection = { viewModel.onToggleSelection(it.name) },
                    onSelectAll = viewModel::onSelectAll,
                    onClearSelection = viewModel::onClearSelection,
                    onShareSelected = { shareRecordings(state.recordings.filter { it.name in state.selected }) },
                    onDeleteSelected = viewModel::deleteSelected,
                    onDeleteFailureShown = viewModel::onDeleteFailureShown,
                    onQueryChange = viewModel::onQueryChange,
                    onSortChange = viewModel::onSortChange,
                    onOpenSettings = { startActivity(Intent(this, SettingsActivity::class.java)) },
                    onBack = ::finish,
                )
            }
        }
    }
}
