package com.silas.screenrecorder.ui.settings

import app.cash.turbine.test
import com.silas.screenrecorder.data.AppSettings
import com.silas.screenrecorder.data.SettingsRepository
import com.silas.screenrecorder.data.ThemeMode
import com.silas.screenrecorder.testutil.MainDispatcherRule
import com.silas.screenrecorder.testutil.testDataStore
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    @get:Rule val folder = TemporaryFolder()

    private fun TestScope.viewModel() = SettingsViewModel(SettingsRepository(testDataStore(folder)))

    @Test
    fun `starts with the default settings`() =
        runTest(mainRule.dispatcher) {
            viewModel().uiState.test {
                assertEquals(AppSettings(), awaitItem())
            }
        }

    @Test
    fun `turning off remembered choices is stored and shown`() =
        runTest(mainRule.dispatcher) {
            val viewModel = viewModel()
            viewModel.uiState.test {
                awaitItem()

                viewModel.onRememberChoicesChange(false)

                assertEquals(false, awaitItem().rememberChoices)
            }
        }

    @Test
    fun `changing the theme is stored and shown`() =
        runTest(mainRule.dispatcher) {
            val viewModel = viewModel()
            viewModel.uiState.test {
                awaitItem()

                viewModel.onThemeModeChange(ThemeMode.Dark)

                assertEquals(ThemeMode.Dark, awaitItem().themeMode)
            }
        }

    @Test
    fun `changing the countdown is stored and shown`() =
        runTest(mainRule.dispatcher) {
            val viewModel = viewModel()
            viewModel.uiState.test {
                awaitItem()

                viewModel.onCountdownChange(5)

                assertEquals(5, awaitItem().countdownSeconds)
            }
        }

    @Test
    fun `changing the auto stop time is stored and shown`() =
        runTest(mainRule.dispatcher) {
            val viewModel = viewModel()
            viewModel.uiState.test {
                awaitItem()

                viewModel.onAutoStopChange(30)

                assertEquals(30, awaitItem().autoStopMinutes)
            }
        }

    @Test
    fun `turning off stopping on low storage is stored and shown`() =
        runTest(mainRule.dispatcher) {
            val viewModel = viewModel()
            viewModel.uiState.test {
                awaitItem()

                viewModel.onStopOnLowStorageChange(false)

                assertEquals(false, awaitItem().stopOnLowStorage)
            }
        }

    @Test
    fun `a chosen folder is stored and shown`() =
        runTest(mainRule.dispatcher) {
            val viewModel = viewModel()
            viewModel.uiState.test {
                awaitItem()

                viewModel.onFolderChange("content://com.android.externalstorage.documents/tree/primary%3AMovies")

                assertEquals(
                    "content://com.android.externalstorage.documents/tree/primary%3AMovies",
                    awaitItem().recordingsFolder,
                )
            }
        }

    @Test
    fun `going back to the default folder clears the choice`() =
        runTest(mainRule.dispatcher) {
            val viewModel = viewModel()
            viewModel.uiState.test {
                awaitItem()
                viewModel.onFolderChange("content://com.android.externalstorage.documents/tree/primary%3AMovies")
                awaitItem()

                viewModel.onFolderChange(null)

                assertEquals(null, awaitItem().recordingsFolder)
            }
        }

    @Test
    fun `one change does not undo another`() =
        runTest(mainRule.dispatcher) {
            val viewModel = viewModel()
            viewModel.uiState.test {
                awaitItem()
                viewModel.onThemeModeChange(ThemeMode.Light)
                awaitItem()

                viewModel.onCountdownChange(3)

                val state = awaitItem()
                assertEquals(ThemeMode.Light, state.themeMode)
                assertEquals(3, state.countdownSeconds)
            }
        }
}
