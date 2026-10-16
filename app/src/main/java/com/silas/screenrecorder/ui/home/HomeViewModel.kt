package com.silas.screenrecorder.ui.home

import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.silas.screenrecorder.data.SettingsRepository
import com.silas.screenrecorder.recording.AudioMode
import com.silas.screenrecorder.recording.VideoQuality
import com.silas.screenrecorder.service.RecordingState
import com.silas.screenrecorder.service.RecordingStateHolder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val quality: VideoQuality = VideoQuality.P720,
    val audioMode: AudioMode = AudioMode.NONE,
    val showOverlay: Boolean = false,
    /** Android 14+: the system asks whether to record the whole screen or a single app. */
    val chooseContent: Boolean = false,
    /** Nothing is drawn over the screen; pause and stop live only in the notification. */
    val cleanScreen: Boolean = true,
    val recordingState: RecordingState = RecordingState.Idle,
    val audioModes: List<AudioMode> = listOf(AudioMode.NONE, AudioMode.MIC),
) {
    val isRecording: Boolean get() = recordingState != RecordingState.Idle

    /** Saving is busy but there is nothing left to stop. */
    val canStop: Boolean get() = isRecording && recordingState != RecordingState.Saving

    /** The floating button exists only when the user asked for it and the screen is not clean. */
    val overlayVisible: Boolean get() = showOverlay && !cleanScreen
}

class HomeViewModel(
    recordingState: StateFlow<RecordingState> = RecordingStateHolder.state,
    deviceAudioSupported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q,
    private val settings: SettingsRepository,
) : ViewModel() {
    private val audioModes =
        buildList {
            add(AudioMode.NONE)
            add(AudioMode.MIC)
            if (deviceAudioSupported) {
                add(AudioMode.DEVICE)
                add(AudioMode.BOTH)
            }
        }
    private val options = MutableStateFlow(HomeUiState(audioModes = audioModes))

    /** Set once the user changes something, so a late read of the saved choices cannot undo it. */
    private var touched = false

    init {
        viewModelScope.launch { restoreSavedChoices() }
    }

    val uiState: StateFlow<HomeUiState> =
        combine(options, recordingState) { options, recording ->
            options.copy(recordingState = recording)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), options.value)

    fun onQualityChange(quality: VideoQuality) = change { it.copy(quality = quality) }

    fun onAudioModeChange(mode: AudioMode) = change { it.copy(audioMode = mode) }

    /** A floating button and a clean screen contradict each other, so turning one on turns the other off. */
    fun onOverlayChange(show: Boolean) =
        change {
            it.copy(showOverlay = show, cleanScreen = if (show) false else it.cleanScreen)
        }

    fun onChooseContentChange(value: Boolean) = change { it.copy(chooseContent = value) }

    fun onCleanScreenChange(enabled: Boolean) =
        change {
            it.copy(cleanScreen = enabled, showOverlay = if (enabled) false else it.showOverlay)
        }

    private fun change(transform: (HomeUiState) -> HomeUiState) {
        touched = true
        options.update(transform)
        saveChoices(options.value)
    }

    private suspend fun restoreSavedChoices() {
        val saved = settings.settings.first()
        if (!saved.rememberChoices || touched) return
        options.update {
            it.copy(
                quality = saved.quality,
                audioMode = saved.audioMode.takeIf { mode -> mode in audioModes } ?: AudioMode.NONE,
                cleanScreen = saved.cleanScreen,
                showOverlay = saved.showOverlay,
                chooseContent = saved.chooseContent,
            )
        }
    }

    /** Saved only while "remember my choices" is on, checked at the moment of writing. */
    private fun saveChoices(choices: HomeUiState) {
        viewModelScope.launch {
            settings.update { current ->
                if (!current.rememberChoices) {
                    current
                } else {
                    current.copy(
                        quality = choices.quality,
                        audioMode = choices.audioMode,
                        cleanScreen = choices.cleanScreen,
                        showOverlay = choices.showOverlay,
                        chooseContent = choices.chooseContent,
                    )
                }
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
