package com.silas.screenrecorder.ui.gallery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.silas.screenrecorder.data.FolderUnavailableException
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
    /** The chosen folder cannot be read (deleted, or access revoked). */
    val folderUnavailable: Boolean = false,
    val query: String = "",
    val sort: RecordingSort = RecordingSort.Newest,
    val isLoading: Boolean = true,
    val deleteFailed: Boolean = false,
    /** Names of the recordings picked for a group action; empty when no selection is under way. */
    val selected: Set<String> = emptySet(),
) {
    val isSelecting: Boolean get() = selected.isNotEmpty()
}

class GalleryViewModel(
    private val repository: RecordingsRepository,
    private val previews: PreviewSource = PreviewSource { RecordingPreview(durationMillis = 0, thumbnail = null) },
) : ViewModel() {
    private data class Loaded(
        val recordings: List<Recording>,
        val storage: StorageInfo?,
        val unavailable: Boolean = false,
    )

    private val loaded = MutableStateFlow<Loaded?>(null)
    private val query = MutableStateFlow("")
    private val sort = MutableStateFlow(RecordingSort.Newest)
    private val deleteFailed = MutableStateFlow(false)
    private val selection = MutableStateFlow<Set<String>>(emptySet())

    val uiState: StateFlow<GalleryUiState> =
        combine(loaded, query, sort, deleteFailed, selection) { loaded, query, sort, failed, picked ->
            val all = loaded?.recordings.orEmpty()
            GalleryUiState(
                recordings = all.search(query).sortedWith(sort),
                totalCount = all.size,
                totalBytes = all.sumOf { it.sizeBytes },
                storage = loaded?.storage,
                folderUnavailable = loaded?.unavailable == true,
                query = query,
                sort = sort,
                isLoading = loaded == null,
                deleteFailed = failed,
                selected = picked.intersect(all.map { it.name }.toSet()),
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

    /** Deletes every selected recording, loads the list once at the end and leaves the selection. */
    fun deleteSelected() {
        viewModelScope.launch {
            val picked = selection.value
            val doomed = loaded.value?.recordings.orEmpty().filter { it.name in picked }
            val failures = doomed.count { !repository.delete(it) }
            selection.value = emptySet()
            load()
            deleteFailed.value = failures > 0
        }
    }

    fun onToggleSelection(name: String) = selection.update { if (name in it) it - name else it + name }

    /** Picks what is on screen, so a search followed by "all" only takes what matched. */
    fun onSelectAll() = selection.update { uiState.value.recordings.map { it.name }.toSet() }

    fun onClearSelection() = selection.update { emptySet() }

    suspend fun preview(recording: Recording): RecordingPreview = previews.load(recording)

    fun onQueryChange(value: String) = query.update { value }

    fun onSortChange(value: RecordingSort) = sort.update { value }

    fun onDeleteFailureShown() = deleteFailed.update { false }

    private suspend fun load() {
        loaded.value =
            try {
                Loaded(repository.list(), repository.storage())
            } catch (_: FolderUnavailableException) {
                Loaded(recordings = emptyList(), storage = null, unavailable = true)
            }
    }
}
