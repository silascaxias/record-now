package com.silas.screenrecorder.ui.onboarding

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.silas.screenrecorder.R
import com.silas.screenrecorder.data.AppSettings
import com.silas.screenrecorder.data.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OnboardingScreenTest {
    @get:Rule val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private var settings by mutableStateOf(AppSettings())

    private fun text(id: Int) = context.getString(id)

    private fun show(onFinish: () -> Unit = {}) =
        compose.setContent {
            OnboardingScreen(
                settings = settings,
                onSettingsChange = { transform -> settings = transform(settings) },
                onFinish = onFinish,
            )
        }

    private fun next() = compose.onNodeWithText(text(R.string.onboarding_next)).performClick()

    @Test
    fun the_first_steps_lead_to_how_the_bubble_is_closed() {
        show()

        compose.onNodeWithText(text(R.string.onboarding_tap_title)).assertIsDisplayed()
        next()
        compose.onNodeWithText(text(R.string.onboarding_options_title)).assertIsDisplayed()
        next()

        compose.onNodeWithText(text(R.string.onboarding_close_title)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.onboarding_close_body)).assertIsDisplayed()
    }

    @Test
    fun the_settings_steps_follow_the_explanation_and_the_last_one_finishes() {
        var finished = 0
        show(onFinish = { finished++ })
        repeat(3) { next() }

        compose.onNodeWithText(text(R.string.onboarding_storage_title)).assertIsDisplayed()
        next()
        compose.onNodeWithText(text(R.string.onboarding_appearance_title)).assertIsDisplayed()
        next()
        compose.onNodeWithText(text(R.string.onboarding_recording_title)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.onboarding_start)).performClick()

        assertEquals(1, finished)
    }

    @Test
    fun a_choice_is_reported_and_what_is_not_chosen_stays_at_the_default() {
        show()
        repeat(4) { next() }

        compose.onNodeWithText(text(R.string.theme_dark)).performClick()

        assertEquals(AppSettings().copy(themeMode = ThemeMode.Dark), settings)
    }

    @Test
    fun skipping_finishes_the_tutorial_at_once_and_changes_nothing() {
        var finished = 0
        show(onFinish = { finished++ })

        compose.onNodeWithText(text(R.string.onboarding_skip)).performClick()

        assertEquals(1, finished)
        assertEquals(AppSettings(), settings)
    }
}
