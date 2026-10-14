package com.silas.screenrecorder.ui.gallery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.silas.screenrecorder.data.PreviewSource
import com.silas.screenrecorder.data.Recording
import com.silas.screenrecorder.data.RecordingPreview
import com.silas.screenrecorder.data.RecordingsRepository
import com.silas.screenrecorder.data.StorageInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GalleryUiState(
    /** Recordings to show: [query] applied, ordered by [sort]. */
    val recordings: List<Recording> = emptyList(),
    /** Totals cover every recording, not only the ones matching [query]. */
    val totalCount: Int = 0,
    val totalBytes: Long = 0,
    val storage: StorageInfo? = null,
    val query: String = "",
    val sort: RecordingSort = RecordingSort.Newest,
    val isLoading: Boolean = true,
    val deleteFailed: Boolean = false,
)

class GalleryViewModel(
    private val repository: RecordingsRepository,
    private val previews: PreviewSource = PreviewSource { RecordingPreview(durationMillis = 0, thumbnail = null) },
) : ViewModel() {
    private data class Loaded(val recordings: List<Recording>, val storage: StorageInfo)

    private val loaded = MutableStateFlow<Loaded?>(null)
    private val query = MutableStateFlow("")
    private val sort = MutableStateFlow(RecordingSort.Newest)
    private val deleteFailed = MutableStateFlow(false)

    val uiState: StateFlow<GalleryUiState> = combine(loaded, query, sort, deleteFailed) { loaded, query, sort, failed ->
        val all = loaded?.recordings.orEmpty()
        GalleryUiState(
            recordings = all.search(query).sortedWith(sort),
            totalCount = all.size,
            totalBytes = all.sumOf { it.sizeBytes },
            storage = loaded?.storage,
            query = query,
            sort = sort,
            isLoading = loaded == null,
            deleteFailed = failed,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, GalleryUiState())

    fun refresh() {
        viewModelScope.launch { load() }
    }

    fun delete(recording: Recording) {
        viewModelScope.launch {
            val deleted = repository.delete(recording)
            load()
            deleteFailed.value = !deleted
        }
    }

    suspend fun preview(recording: Recording): RecordingPreview = previews.load(recording)

    fun onQueryChange(value: String) = query.update { value }

    fun onSortChange(value: RecordingSort) = sort.update { value }

    fun onDeleteFailureShown() = deleteFailed.update { false }

    private suspend fun load() {
        loaded.value = Loaded(repository.list(), repository.storage())
    }
}
