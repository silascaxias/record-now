package com.silas.screenrecorder.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.silas.screenrecorder.data.AppSettings
import com.silas.screenrecorder.data.SettingsRepository
import com.silas.screenrecorder.data.StorageLocation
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

    fun onStorageLocationChange(location: StorageLocation) = change { it.copy(storageLocation = location) }

    /** Stores a change to any setting; the tutorial uses it to offer all of them. */
    fun change(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { repository.update(transform) }
    }
}

fun settingsViewModelFactory(context: Context): ViewModelProvider.Factory =
    viewModelFactory {
        initializer { SettingsViewModel(SettingsRepository.create(context.applicationContext)) }
    }
