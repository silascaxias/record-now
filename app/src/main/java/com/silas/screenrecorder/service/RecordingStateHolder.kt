package com.silas.screenrecorder.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class RecordingState { Idle, Starting, Recording, Paused, Saving }

/**
 * Process-wide recording state. The service and the UI live in the same process, so a flow
 * replaces the broadcast the first version used to tell the UI about changes.
 */
object RecordingStateHolder {
    private val mutableState = MutableStateFlow(RecordingState.Idle)
    val state: StateFlow<RecordingState> = mutableState.asStateFlow()

    internal fun update(value: RecordingState) {
        mutableState.value = value
    }
}
