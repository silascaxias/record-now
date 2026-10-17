package com.silas.screenrecorder.ui.home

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
class HeadphonesRequiredDialogTest {
    @get:Rule val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun the_dialog_shows_the_whole_message_and_an_ok_button() {
        compose.setContent { HeadphonesRequiredDialog(onDismiss = {}) }

        compose.onNodeWithText(context.getString(R.string.dialog_headphones_title)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.dialog_headphones_message)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.dialog_ok)).assertIsDisplayed()
    }

    @Test
    fun pressing_ok_dismisses_the_dialog() {
        var dismissed = 0
        compose.setContent { HeadphonesRequiredDialog(onDismiss = { dismissed++ }) }

        compose.onNodeWithText(context.getString(R.string.dialog_ok)).performClick()

        assertEquals(1, dismissed)
    }
}
