package com.silas.screenrecorder.ui.gallery

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.silas.screenrecorder.R
import com.silas.screenrecorder.data.Recording
import com.silas.screenrecorder.data.RecordingPreview
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GallerySelectionTest {
    @get:Rule val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val first = Recording(id = "1", name = "first.mp4", lastModified = 2_000, sizeBytes = 1_000)
    private val second = Recording(id = "2", name = "second.mp4", lastModified = 1_000, sizeBytes = 2_000)

    private class Calls {
        val toggled = mutableListOf<String>()
        var selectAll = 0
        var shared = 0
        var deleted = 0
    }

    private fun show(
        selected: Set<String>,
        calls: Calls,
    ) {
        compose.setContent {
            GalleryScreen(
                state =
                    GalleryUiState(
                        recordings = listOf(first, second),
                        totalCount = 2,
                        totalBytes = 3_000,
                        isLoading = false,
                        selected = selected,
                    ),
                loadPreview = { RecordingPreview(durationMillis = 0, thumbnail = null) },
                onResume = {},
                onPlay = {},
                onTrim = {},
                onShare = {},
                onDelete = {},
                onToggleSelection = { calls.toggled += it.name },
                onSelectAll = { calls.selectAll++ },
                onClearSelection = {},
                onShareSelected = { calls.shared++ },
                onDeleteSelected = { calls.deleted++ },
                onDeleteFailureShown = {},
                onQueryChange = {},
                onSortChange = {},
                onOpenSettings = {},
                onBack = {},
            )
        }
    }

    @Test
    fun a_long_press_on_a_recording_starts_the_selection() {
        val calls = Calls()
        show(selected = emptySet(), calls = calls)

        compose.onNodeWithText(first.name).performTouchInput { longClick() }

        assertEquals(listOf(first.name), calls.toggled)
    }

    @Test
    fun while_selecting_a_tap_toggles_the_recording_and_the_bar_shows_the_count() {
        val calls = Calls()
        show(selected = setOf(first.name), calls = calls)

        val count = context.resources.getQuantityString(R.plurals.gallery_selected_count, 1, 1)
        compose.onNodeWithText(count).assertIsDisplayed()
        compose.onNodeWithText(second.name).performClick()

        assertEquals(listOf(second.name), calls.toggled)
    }

    @Test
    fun the_bar_selects_all_and_shares() {
        val calls = Calls()
        show(selected = setOf(first.name, second.name), calls = calls)

        compose.onNodeWithText(context.getString(R.string.gallery_select_all)).performClick()
        compose.onNodeWithContentDescription(context.getString(R.string.gallery_share)).performClick()

        assertEquals(1, calls.selectAll)
        assertEquals(1, calls.shared)
    }

    @Test
    fun deleting_the_selection_asks_first_and_then_deletes() {
        val calls = Calls()
        show(selected = setOf(first.name, second.name), calls = calls)

        compose.onNodeWithContentDescription(context.getString(R.string.gallery_delete)).performClick()
        assertEquals(0, calls.deleted)
        compose.onNodeWithText(context.getString(R.string.gallery_delete)).performClick()

        assertEquals(1, calls.deleted)
    }
}
