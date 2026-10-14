package com.silas.screenrecorder.ui.gallery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.silas.screenrecorder.data.Recording
import com.silas.screenrecorder.data.RecordingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GalleryUiState(
    val recordings: List<Recording> = emptyList(),
    val isLoading: Boolean = true,
    val deleteFailed: Boolean = false,
)

class GalleryViewModel(private val repository: RecordingsRepository) : ViewModel() {
    private val mutableState = MutableStateFlow(GalleryUiState())
    val uiState: StateFlow<GalleryUiState> = mutableState.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            val recordings = repository.list()
            mutableState.update { it.copy(recordings = recordings, isLoading = false) }
        }
    }

    fun delete(recording: Recording) {
        viewModelScope.launch {
            val deleted = repository.delete(recording)
            val recordings = repository.list()
            mutableState.update {
                it.copy(recordings = recordings, isLoading = false, deleteFailed = !deleted)
            }
        }
    }

    fun onDeleteFailureShown() = mutableState.update { it.copy(deleteFailed = false) }
}
