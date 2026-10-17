package com.silas.screenrecorder.ui.result

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.silas.screenrecorder.R
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RecordingResultDialogTest {
    @get:Rule val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val message = "Gravação salva: Rec_2026-10-16.mp4"

    @Test
    fun the_dialog_shows_the_whole_message_with_save_and_delete() {
        compose.setContent { RecordingResultDialog(message, onSave = {}, onDelete = {}) }

        compose.onNodeWithText(context.getString(R.string.result_dialog_title)).assertIsDisplayed()
        compose.onNodeWithText(message).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.result_dialog_save)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.result_dialog_delete)).assertIsDisplayed()
    }

    @Test
    fun save_keeps_the_recording_and_delete_removes_it() {
        var saved = 0
        var deleted = 0
        compose.setContent { RecordingResultDialog(message, onSave = { saved++ }, onDelete = { deleted++ }) }

        compose.onNodeWithText(context.getString(R.string.result_dialog_save)).performClick()
        compose.onNodeWithText(context.getString(R.string.result_dialog_delete)).performClick()

        assertEquals(1, saved)
        assertEquals(1, deleted)
    }
}
