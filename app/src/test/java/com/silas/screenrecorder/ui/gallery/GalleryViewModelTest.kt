package com.silas.screenrecorder.ui.gallery

import com.silas.screenrecorder.data.RecordingsRepository
import com.silas.screenrecorder.testutil.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class GalleryViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()
    @get:Rule val folder = TemporaryFolder()

    private val directory by lazy { File(folder.root, "Recordings").apply { mkdirs() } }
    private val viewModel by lazy {
        GalleryViewModel(RecordingsRepository(directory, mainRule.dispatcher))
    }

    private fun video(name: String, modified: Long) =
        File(directory, name).apply {
            writeText("x")
            setLastModified(modified)
        }

    @Test
    fun `before the first load the screen is loading with nothing listed`() {
        val state = viewModel.uiState.value

        assertTrue(state.isLoading)
        assertEquals(emptyList<String>(), state.recordings.map { it.name })
    }

    @Test
    fun `refresh lists recordings newest first and stops loading`() = runTest(mainRule.dispatcher) {
        video("old.mp4", 1_000_000)
        video("new.mp4", 2_000_000)

        viewModel.refresh()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals(listOf("new.mp4", "old.mp4"), state.recordings.map { it.name })
    }

    @Test
    fun `an empty folder results in an empty list that is not loading`() = runTest(mainRule.dispatcher) {
        viewModel.refresh()

        assertFalse(viewModel.uiState.value.isLoading)
        assertTrue(viewModel.uiState.value.recordings.isEmpty())
    }

    @Test
    fun `deleting removes the file from disk and from the list`() = runTest(mainRule.dispatcher) {
        val doomed = video("doomed.mp4", 1_000_000)
        video("kept.mp4", 2_000_000)
        viewModel.refresh()

        viewModel.delete(viewModel.uiState.value.recordings.single { it.name == "doomed.mp4" })

        assertFalse(doomed.exists())
        assertEquals(listOf("kept.mp4"), viewModel.uiState.value.recordings.map { it.name })
        assertFalse(viewModel.uiState.value.deleteFailed)
    }

    @Test
    fun `a failed delete is reported once and can be acknowledged`() = runTest(mainRule.dispatcher) {
        val file = video("ghost.mp4", 1_000_000)
        viewModel.refresh()
        val recording = viewModel.uiState.value.recordings.single()
        file.delete()

        viewModel.delete(recording)
        assertTrue(viewModel.uiState.value.deleteFailed)

        viewModel.onDeleteFailureShown()
        assertFalse(viewModel.uiState.value.deleteFailed)
    }
}
