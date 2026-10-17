package com.silas.screenrecorder.ui.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.silas.screenrecorder.R
import com.silas.screenrecorder.data.StorageLocation
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StorageLocationSectionTest {
    @get:Rule val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun show(
        selected: StorageLocation = StorageLocation.Public,
        publicAvailable: Boolean = true,
        onChange: (StorageLocation) -> Unit = {},
    ) = compose.setContent { StorageLocationSection(selected, publicAvailable, onChange) }

    @Test
    fun choosing_the_other_place_asks_first_and_only_changes_after_confirming() {
        val changes = mutableListOf<StorageLocation>()
        show(onChange = { changes += it })

        compose.onNodeWithText(context.getString(R.string.settings_storage_private)).performClick()

        compose.onNodeWithText(context.getString(R.string.settings_storage_switch_title)).assertIsDisplayed()
        assertEquals(emptyList<StorageLocation>(), changes)

        compose.onNodeWithText(context.getString(R.string.settings_storage_switch_confirm)).performClick()

        assertEquals(listOf(StorageLocation.Private), changes)
    }

    @Test
    fun cancelling_the_warning_changes_nothing() {
        val changes = mutableListOf<StorageLocation>()
        show(onChange = { changes += it })
        compose.onNodeWithText(context.getString(R.string.settings_storage_private)).performClick()

        compose.onNodeWithText(context.getString(R.string.gallery_cancel)).performClick()

        compose.onNodeWithText(context.getString(R.string.settings_storage_switch_title)).assertDoesNotExist()
        assertEquals(emptyList<StorageLocation>(), changes)
    }

    @Test
    fun choosing_the_place_already_in_use_does_not_ask() {
        show(selected = StorageLocation.Public)

        compose.onNodeWithText(context.getString(R.string.settings_storage_public)).performClick()

        compose.onNodeWithText(context.getString(R.string.settings_storage_switch_title)).assertDoesNotExist()
    }

    @Test
    fun without_the_public_place_only_the_private_one_is_offered_with_a_note() {
        show(publicAvailable = false)

        compose.onNodeWithText(context.getString(R.string.settings_storage_public)).assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.settings_storage_private)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.settings_storage_old_android)).assertIsDisplayed()
    }
}
