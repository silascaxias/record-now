package com.silas.screenrecorder.ui.gallery

import com.silas.screenrecorder.data.RecordingsRepository
import com.silas.screenrecorder.testutil.FailingRecordingStore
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
        GalleryViewModel(RecordingsRepository.forFolder(directory, mainRule.dispatcher))
    }

    private fun video(
        name: String,
        modified: Long,
        content: String = "x",
    ) = File(directory, name).apply {
        writeText(content)
        setLastModified(modified)
    }

    @Test
    fun `before the first load the screen is loading with nothing listed`() {
        val state = viewModel.uiState.value

        assertTrue(state.isLoading)
        assertEquals(emptyList<String>(), state.recordings.map { it.name })
    }

    @Test
    fun `refresh lists recordings newest first and stops loading`() =
        runTest(mainRule.dispatcher) {
            video("old.mp4", 1_000_000)
            video("new.mp4", 2_000_000)

            viewModel.refresh()

            val state = viewModel.uiState.value
            assertFalse(state.isLoading)
            assertEquals(listOf("new.mp4", "old.mp4"), state.recordings.map { it.name })
        }

    @Test
    fun `an empty folder results in an empty list that is not loading`() =
        runTest(mainRule.dispatcher) {
            viewModel.refresh()

            assertFalse(viewModel.uiState.value.isLoading)
            assertTrue(viewModel.uiState.value.recordings.isEmpty())
        }

    @Test
    fun `deleting removes the file from disk and from the list`() =
        runTest(mainRule.dispatcher) {
            val doomed = video("doomed.mp4", 1_000_000)
            video("kept.mp4", 2_000_000)
            viewModel.refresh()

            viewModel.delete(viewModel.uiState.value.recordings.single { it.name == "doomed.mp4" })

            assertFalse(doomed.exists())
            assertEquals(listOf("kept.mp4"), viewModel.uiState.value.recordings.map { it.name })
            assertFalse(viewModel.uiState.value.deleteFailed)
        }

    @Test
    fun `a failed delete is reported once and can be acknowledged`() =
        runTest(mainRule.dispatcher) {
            val file = video("ghost.mp4", 1_000_000)
            viewModel.refresh()
            val recording = viewModel.uiState.value.recordings.single()
            file.delete()

            viewModel.delete(recording)
            assertTrue(viewModel.uiState.value.deleteFailed)

            viewModel.onDeleteFailureShown()
            assertFalse(viewModel.uiState.value.deleteFailed)
        }

    @Test
    fun `searching narrows the visible list but not the totals`() =
        runTest(mainRule.dispatcher) {
            video("Gravação_a.mp4", 1_000_000, content = "12345")
            video("Gravação_b.mp4", 2_000_000, content = "123")
            viewModel.refresh()

            viewModel.onQueryChange("_b")

            val state = viewModel.uiState.value
            assertEquals(listOf("Gravação_b.mp4"), state.recordings.map { it.name })
            assertEquals("_b", state.query)
            assertEquals(2, state.totalCount)
            assertEquals(8L, state.totalBytes)
        }

    @Test
    fun `changing the sort reorders the list`() =
        runTest(mainRule.dispatcher) {
            video("small.mp4", 3_000_000, content = "1")
            video("big.mp4", 1_000_000, content = "12345")
            viewModel.refresh()

            viewModel.onSortChange(RecordingSort.Largest)
            assertEquals(listOf("big.mp4", "small.mp4"), viewModel.uiState.value.recordings.map { it.name })

            viewModel.onSortChange(RecordingSort.Oldest)
            assertEquals(listOf("big.mp4", "small.mp4"), viewModel.uiState.value.recordings.map { it.name })

            viewModel.onSortChange(RecordingSort.Newest)
            assertEquals(listOf("small.mp4", "big.mp4"), viewModel.uiState.value.recordings.map { it.name })
        }

    @Test
    fun `the query and the sort survive a refresh`() =
        runTest(mainRule.dispatcher) {
            video("keep.mp4", 1_000_000)
            video("other.mp4", 2_000_000)
            viewModel.refresh()
            viewModel.onQueryChange("keep")
            viewModel.onSortChange(RecordingSort.Oldest)

            viewModel.refresh()

            val state = viewModel.uiState.value
            assertEquals("keep", state.query)
            assertEquals(RecordingSort.Oldest, state.sort)
            assertEquals(listOf("keep.mp4"), state.recordings.map { it.name })
        }

    @Test
    fun `a folder that cannot be read is flagged instead of shown as empty`() =
        runTest(mainRule.dispatcher) {
            val unreadable =
                RecordingsRepository(currentStore = {
                    FailingRecordingStore()
                }, fallbackStore = FailingRecordingStore(isDefault = true))
            val viewModel = GalleryViewModel(unreadable)

            viewModel.refresh()

            val state = viewModel.uiState.value
            assertTrue(state.folderUnavailable)
            assertFalse(state.isLoading)
            assertTrue(state.recordings.isEmpty())
        }

    @Test
    fun `a readable folder is not flagged`() =
        runTest(mainRule.dispatcher) {
            viewModel.refresh()

            assertFalse(viewModel.uiState.value.folderUnavailable)
        }

    @Test
    fun `storage information is available after loading`() =
        runTest(mainRule.dispatcher) {
            viewModel.refresh()

            val storage = viewModel.uiState.value.storage
            assertTrue(storage != null && storage.totalBytes > 0)
        }

    @Test
    fun `toggling a recording adds it to the selection and a second toggle removes it`() =
        runTest(mainRule.dispatcher) {
            video("a.mp4", 1_000_000)
            video("b.mp4", 2_000_000)
            viewModel.refresh()

            viewModel.onToggleSelection("a.mp4")
            assertEquals(setOf("a.mp4"), viewModel.uiState.value.selected)
            assertTrue(viewModel.uiState.value.isSelecting)

            viewModel.onToggleSelection("a.mp4")
            assertTrue(viewModel.uiState.value.selected.isEmpty())
            assertFalse(viewModel.uiState.value.isSelecting)
        }

    @Test
    fun `selecting all only takes what matches the search`() =
        runTest(mainRule.dispatcher) {
            video("Gravação_a.mp4", 1_000_000)
            video("Gravação_b.mp4", 2_000_000)
            video("Gravação_b2.mp4", 3_000_000)
            viewModel.refresh()
            viewModel.onQueryChange("_b")

            viewModel.onSelectAll()

            assertEquals(setOf("Gravação_b.mp4", "Gravação_b2.mp4"), viewModel.uiState.value.selected)
        }

    @Test
    fun `clearing the selection leaves nothing picked`() =
        runTest(mainRule.dispatcher) {
            video("a.mp4", 1_000_000)
            viewModel.refresh()
            viewModel.onSelectAll()

            viewModel.onClearSelection()

            assertTrue(viewModel.uiState.value.selected.isEmpty())
        }

    @Test
    fun `deleting the selection removes every picked file and ends the selection`() =
        runTest(mainRule.dispatcher) {
            val first = video("first.mp4", 1_000_000)
            val second = video("second.mp4", 2_000_000)
            val kept = video("kept.mp4", 3_000_000)
            viewModel.refresh()
            viewModel.onToggleSelection("first.mp4")
            viewModel.onToggleSelection("second.mp4")

            viewModel.deleteSelected()

            assertFalse(first.exists())
            assertFalse(second.exists())
            assertTrue(kept.exists())
            assertEquals(listOf("kept.mp4"), viewModel.uiState.value.recordings.map { it.name })
            assertTrue(viewModel.uiState.value.selected.isEmpty())
            assertFalse(viewModel.uiState.value.deleteFailed)
        }

    @Test
    fun `a failure while deleting several is reported and the others are still deleted`() =
        runTest(mainRule.dispatcher) {
            val ghost = video("ghost.mp4", 1_000_000)
            val real = video("real.mp4", 2_000_000)
            viewModel.refresh()
            viewModel.onSelectAll()
            ghost.delete()

            viewModel.deleteSelected()

            assertFalse(real.exists())
            assertTrue(viewModel.uiState.value.deleteFailed)
            assertTrue(viewModel.uiState.value.selected.isEmpty())
        }

    @Test
    fun `a recording that disappears leaves the selection`() =
        runTest(mainRule.dispatcher) {
            val gone = video("gone.mp4", 1_000_000)
            video("here.mp4", 2_000_000)
            viewModel.refresh()
            viewModel.onSelectAll()

            gone.delete()
            viewModel.refresh()

            assertEquals(setOf("here.mp4"), viewModel.uiState.value.selected)
        }
}
