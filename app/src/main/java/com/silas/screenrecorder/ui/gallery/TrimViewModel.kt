package com.silas.screenrecorder.ui.gallery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.silas.screenrecorder.data.PublishOutcome
import com.silas.screenrecorder.data.Recording
import com.silas.screenrecorder.data.RecordingMetadata
import com.silas.screenrecorder.data.RecordingsRepository
import com.silas.screenrecorder.data.contentUri
import com.silas.screenrecorder.recording.AudioMode
import com.silas.screenrecorder.recording.TrimEngine
import com.silas.screenrecorder.recording.TrimPlanner
import com.silas.screenrecorder.recording.VideoProbe
import com.silas.screenrecorder.recording.VideoQuality
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/** How a save attempt ended; shown once and then cleared. */
sealed interface TrimResult {
    data class Saved(val name: String) : TrimResult

    data object Failed : TrimResult

    data object TooShort : TrimResult
}

data class TrimUiState(
    val durationMs: Long = 0,
    val startMs: Long = 0,
    val endMs: Long = 0,
    /** False until the video has been read; a failed read leaves it false and sets [result]. */
    val isReady: Boolean = false,
    val isSaving: Boolean = false,
    val result: TrimResult? = null,
)

class TrimViewModel(
    private val recording: Recording,
    private val repository: RecordingsRepository,
    private val engine: TrimEngine,
) : ViewModel() {
    private val _uiState = MutableStateFlow(TrimUiState())
    val uiState: StateFlow<TrimUiState> = _uiState.asStateFlow()

    private var probe: VideoProbe? = null

    init {
        viewModelScope.launch { load() }
    }

    fun onRangeChange(
        startMs: Long,
        endMs: Long,
    ) = _uiState.update { it.copy(startMs = startMs, endMs = endMs) }

    fun onResultShown() = _uiState.update { it.copy(result = null) }

    fun save() {
        val state = _uiState.value
        val probe = probe
        if (probe == null || state.isSaving) return
        if (state.endMs - state.startMs < MIN_LENGTH_MS) {
            finish(TrimResult.TooShort)
            return
        }
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch { finish(trimAndPublish(probe, state)) }
    }

    private suspend fun load() {
        try {
            val loaded = engine.probe(recording.contentUri())
            probe = loaded
            val durationMs = loaded.durationUs / MICROS_PER_MILLI
            _uiState.update { it.copy(durationMs = durationMs, endMs = durationMs, isReady = true) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            finish(TrimResult.Failed)
        }
    }

    private suspend fun trimAndPublish(
        probe: VideoProbe,
        state: TrimUiState,
    ): TrimResult {
        val range =
            TrimPlanner.plan(
                keyframesUs = probe.keyframesUs,
                durationUs = probe.durationUs,
                startUs = state.startMs * MICROS_PER_MILLI,
                endUs = state.endMs * MICROS_PER_MILLI,
            ) ?: return TrimResult.TooShort
        var temporary: File? = null
        return try {
            val file = repository.newTemporaryFile().also { temporary = it }
            engine.trim(recording.contentUri(), file, range)
            publish(file)
        } catch (cancelled: CancellationException) {
            temporary?.delete()
            throw cancelled
        } catch (_: Exception) {
            temporary?.delete()
            TrimResult.Failed
        }
    }

    private suspend fun publish(file: File): TrimResult {
        val metadata = originalMetadata() ?: RecordingMetadata(VideoQuality.NATIVE, AudioMode.NONE)
        return when (val outcome = repository.publish(file, metadata)) {
            is PublishOutcome.Saved -> TrimResult.Saved(outcome.name)
            is PublishOutcome.SavedInDefaultFolder -> TrimResult.Saved(outcome.name)
            PublishOutcome.NotSaved -> TrimResult.Failed
        }
    }

    private suspend fun originalMetadata(): RecordingMetadata? =
        try {
            repository.list().firstOrNull { it.id == recording.id }?.metadata
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }

    private fun finish(result: TrimResult) = _uiState.update { it.copy(isSaving = false, result = result) }

    private companion object {
        const val MICROS_PER_MILLI = 1_000L
        const val MIN_LENGTH_MS = 1_000L
    }
}
