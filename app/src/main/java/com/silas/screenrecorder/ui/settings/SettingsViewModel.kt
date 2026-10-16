package com.silas.screenrecorder.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.silas.screenrecorder.data.AppSettings
import com.silas.screenrecorder.data.SettingsRepository
import com.silas.screenrecorder.data.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val repository: SettingsRepository) : ViewModel() {
    val uiState: StateFlow<AppSettings> =
        repository.settings
            .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    fun onRememberChoicesChange(enabled: Boolean) = change { it.copy(rememberChoices = enabled) }

    fun onThemeModeChange(mode: ThemeMode) = change { it.copy(themeMode = mode) }

    fun onCountdownChange(seconds: Int) = change { it.copy(countdownSeconds = seconds) }

    fun onAutoStopChange(minutes: Int) = change { it.copy(autoStopMinutes = minutes) }

    fun onStopOnLowStorageChange(enabled: Boolean) = change { it.copy(stopOnLowStorage = enabled) }

    /** A tree URI as text, or null to go back to the default folder. */
    fun onFolderChange(folder: String?) = change { it.copy(recordingsFolder = folder) }

    private fun change(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { repository.update(transform) }
    }
}
