package com.silas.screenrecorder.ui.home

import app.cash.turbine.test
import com.silas.screenrecorder.recording.AudioMode
import com.silas.screenrecorder.recording.VideoQuality
import com.silas.screenrecorder.service.RecordingState
import com.silas.screenrecorder.testutil.MainDispatcherRule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class HomeViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val recordingState = MutableStateFlow(RecordingState.Idle)

    private fun viewModel(deviceAudioSupported: Boolean = true) =
        HomeViewModel(recordingState, deviceAudioSupported)

    @Test
    fun `starts with 720p, no audio, a clean screen and nothing recording`() = runTest(mainRule.dispatcher) {
        viewModel().uiState.test {
            val state = awaitItem()

            assertEquals(VideoQuality.P720, state.quality)
            assertEquals(AudioMode.NONE, state.audioMode)
            assertEquals(true, state.cleanScreen)
            assertEquals(false, state.showOverlay)
            assertEquals(RecordingState.Idle, state.recordingState)
        }
    }

    @Test
    fun `turning the floating button on turns the clean screen off`() = runTest(mainRule.dispatcher) {
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitItem()

            viewModel.onOverlayChange(true)

            val state = awaitItem()
            assertEquals(true, state.showOverlay)
            assertEquals(false, state.cleanScreen)
        }
    }

    @Test
    fun `turning the clean screen on hides the floating button`() = runTest(mainRule.dispatcher) {
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitItem()
            viewModel.onOverlayChange(true)
            awaitItem()

            viewModel.onCleanScreenChange(true)

            val state = awaitItem()
            assertEquals(true, state.cleanScreen)
            assertEquals(false, state.showOverlay)
        }
    }

    @Test
    fun `the floating button is only shown when the clean screen is off`() = runTest(mainRule.dispatcher) {
        val viewModel = viewModel()
        viewModel.uiState.test {
            assertEquals(false, awaitItem().overlayVisible)

            viewModel.onOverlayChange(true)
            assertEquals(true, awaitItem().overlayVisible)

            viewModel.onCleanScreenChange(true)
            assertEquals(false, awaitItem().overlayVisible)
        }
    }

    @Test
    fun `device audio is offered only where the platform supports it`() = runTest(mainRule.dispatcher) {
        viewModel(deviceAudioSupported = true).uiState.test {
            assertEquals(listOf(AudioMode.NONE, AudioMode.MIC, AudioMode.DEVICE), awaitItem().audioModes)
        }
        viewModel(deviceAudioSupported = false).uiState.test {
            assertEquals(listOf(AudioMode.NONE, AudioMode.MIC), awaitItem().audioModes)
        }
    }

    @Test
    fun `choosing quality, audio and overlay is reflected in the state`() = runTest(mainRule.dispatcher) {
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitItem()

            viewModel.onQualityChange(VideoQuality.P1080)
            assertEquals(VideoQuality.P1080, awaitItem().quality)

            viewModel.onAudioModeChange(AudioMode.MIC)
            assertEquals(AudioMode.MIC, awaitItem().audioMode)

            viewModel.onOverlayChange(true)
            assertEquals(true, awaitItem().showOverlay)
        }
    }

    @Test
    fun `the recording state published by the service flows into the ui state`() = runTest(mainRule.dispatcher) {
        viewModel().uiState.test {
            awaitItem()

            recordingState.value = RecordingState.Recording
            assertEquals(RecordingState.Recording, awaitItem().recordingState)

            recordingState.value = RecordingState.Paused
            assertEquals(RecordingState.Paused, awaitItem().recordingState)
        }
    }
}
