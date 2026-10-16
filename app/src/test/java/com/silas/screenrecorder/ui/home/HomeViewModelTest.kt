package com.silas.screenrecorder.ui.home

import app.cash.turbine.test
import com.silas.screenrecorder.data.SettingsRepository
import com.silas.screenrecorder.recording.AudioMode
import com.silas.screenrecorder.recording.VideoQuality
import com.silas.screenrecorder.service.RecordingState
import com.silas.screenrecorder.testutil.MainDispatcherRule
import com.silas.screenrecorder.testutil.testDataStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class HomeViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    @get:Rule val folder = TemporaryFolder()

    private val recordingState = MutableStateFlow(RecordingState.Idle)

    private fun TestScope.newSettings() = SettingsRepository(testDataStore(folder))

    private fun TestScope.viewModel(
        deviceAudioSupported: Boolean = true,
        settings: SettingsRepository = newSettings(),
    ) = HomeViewModel(recordingState, deviceAudioSupported, settings)

    @Test
    fun `starts with 720p, no audio, a clean screen and nothing recording`() =
        runTest(mainRule.dispatcher) {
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
    fun `turning the floating button on turns the clean screen off`() =
        runTest(mainRule.dispatcher) {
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
    fun `turning the clean screen on hides the floating button`() =
        runTest(mainRule.dispatcher) {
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
    fun `the floating button is only shown when the clean screen is off`() =
        runTest(mainRule.dispatcher) {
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
    fun `device audio is offered only where the platform supports it`() =
        runTest(mainRule.dispatcher) {
            viewModel(deviceAudioSupported = true).uiState.test {
                assertEquals(
                    listOf(AudioMode.NONE, AudioMode.MIC, AudioMode.DEVICE, AudioMode.BOTH),
                    awaitItem().audioModes,
                )
            }
            viewModel(deviceAudioSupported = false).uiState.test {
                assertEquals(listOf(AudioMode.NONE, AudioMode.MIC), awaitItem().audioModes)
            }
        }

    @Test
    fun `choosing quality, audio and overlay is reflected in the state`() =
        runTest(mainRule.dispatcher) {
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
    fun `choosing to record a single app is reflected in the state and saved`() =
        runTest(mainRule.dispatcher) {
            val settings = newSettings()
            val viewModel = viewModel(settings = settings)
            viewModel.uiState.test {
                assertEquals(false, awaitItem().chooseContent)

                viewModel.onChooseContentChange(true)
                assertEquals(true, awaitItem().chooseContent)
                cancelAndIgnoreRemainingEvents()
            }

            assertEquals(true, settings.settings.first().chooseContent)
        }

    @Test
    fun `the saved choice of content is restored`() =
        runTest(mainRule.dispatcher) {
            val settings = newSettings()
            settings.update { it.copy(chooseContent = true) }

            viewModel(settings = settings).uiState.test {
                assertEquals(true, awaitItem().chooseContent)
            }
        }

    @Test
    fun `the recording state published by the service flows into the ui state`() =
        runTest(mainRule.dispatcher) {
            viewModel().uiState.test {
                awaitItem()

                recordingState.value = RecordingState.Recording
                assertEquals(RecordingState.Recording, awaitItem().recordingState)

                recordingState.value = RecordingState.Paused
                assertEquals(RecordingState.Paused, awaitItem().recordingState)
            }
        }

    @Test
    fun `a recording that is still starting already counts as busy`() =
        runTest(mainRule.dispatcher) {
            viewModel().uiState.test {
                assertEquals(false, awaitItem().isRecording)

                recordingState.value = RecordingState.Starting

                val state = awaitItem()
                assertEquals(RecordingState.Starting, state.recordingState)
                assertEquals(true, state.isRecording)
            }
        }

    @Test
    fun `saved choices are restored when remembering is on`() =
        runTest(mainRule.dispatcher) {
            val settings = newSettings()
            settings.update {
                it.copy(
                    quality = VideoQuality.P1080,
                    audioMode = AudioMode.MIC,
                    cleanScreen = false,
                    showOverlay = true,
                )
            }

            viewModel(settings = settings).uiState.test {
                val state = awaitItem()

                assertEquals(VideoQuality.P1080, state.quality)
                assertEquals(AudioMode.MIC, state.audioMode)
                assertEquals(false, state.cleanScreen)
                assertEquals(true, state.showOverlay)
            }
        }

    @Test
    fun `saved choices are ignored when remembering is off`() =
        runTest(mainRule.dispatcher) {
            val settings = newSettings()
            settings.update {
                it.copy(
                    rememberChoices = false,
                    quality = VideoQuality.NATIVE,
                    audioMode = AudioMode.MIC,
                )
            }

            viewModel(settings = settings).uiState.test {
                val state = awaitItem()

                assertEquals(VideoQuality.P720, state.quality)
                assertEquals(AudioMode.NONE, state.audioMode)
            }
        }

    @Test
    fun `a saved audio mode the device cannot record falls back to no audio`() =
        runTest(mainRule.dispatcher) {
            val settings = newSettings()
            settings.update { it.copy(audioMode = AudioMode.DEVICE) }

            viewModel(deviceAudioSupported = false, settings = settings).uiState.test {
                assertEquals(AudioMode.NONE, awaitItem().audioMode)
            }
        }

    @Test
    fun `changes are saved when remembering is on`() =
        runTest(mainRule.dispatcher) {
            val settings = newSettings()
            val viewModel = viewModel(settings = settings)
            viewModel.uiState.test {
                awaitItem()

                viewModel.onQualityChange(VideoQuality.P1080)
                viewModel.onAudioModeChange(AudioMode.MIC)
                viewModel.onOverlayChange(true)
                cancelAndIgnoreRemainingEvents()
            }

            val saved = settings.settings.first()
            assertEquals(VideoQuality.P1080, saved.quality)
            assertEquals(AudioMode.MIC, saved.audioMode)
            assertEquals(true, saved.showOverlay)
            assertEquals(false, saved.cleanScreen)
        }

    @Test
    fun `changes are not saved when remembering is off`() =
        runTest(mainRule.dispatcher) {
            val settings = newSettings()
            settings.update { it.copy(rememberChoices = false) }
            val viewModel = viewModel(settings = settings)
            viewModel.uiState.test {
                awaitItem()

                viewModel.onQualityChange(VideoQuality.NATIVE)
                cancelAndIgnoreRemainingEvents()
            }

            assertEquals(VideoQuality.P720, settings.settings.first().quality)
        }
}
