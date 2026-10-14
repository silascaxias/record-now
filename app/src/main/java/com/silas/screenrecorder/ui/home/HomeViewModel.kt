package com.silas.screenrecorder.ui.home

import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.silas.screenrecorder.recording.AudioMode
import com.silas.screenrecorder.recording.VideoQuality
import com.silas.screenrecorder.service.RecordingState
import com.silas.screenrecorder.service.RecordingStateHolder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class HomeUiState(
    val quality: VideoQuality = VideoQuality.P720,
    val audioMode: AudioMode = AudioMode.NONE,
    val showOverlay: Boolean = false,
    val recordingState: RecordingState = RecordingState.Idle,
    val audioModes: List<AudioMode> = listOf(AudioMode.NONE, AudioMode.MIC),
) {
    val isRecording: Boolean get() = recordingState != RecordingState.Idle
}

class HomeViewModel(
    recordingState: StateFlow<RecordingState> = RecordingStateHolder.state,
    deviceAudioSupported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q,
) : ViewModel() {
    private val audioModes = buildList {
        add(AudioMode.NONE)
        add(AudioMode.MIC)
        if (deviceAudioSupported) add(AudioMode.DEVICE)
    }
    private val options = MutableStateFlow(HomeUiState(audioModes = audioModes))

    val uiState: StateFlow<HomeUiState> = combine(options, recordingState) { options, recording ->
        options.copy(recordingState = recording)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), options.value)

    fun onQualityChange(quality: VideoQuality) = options.update { it.copy(quality = quality) }

    fun onAudioModeChange(mode: AudioMode) = options.update { it.copy(audioMode = mode) }

    fun onOverlayChange(show: Boolean) = options.update { it.copy(showOverlay = show) }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
