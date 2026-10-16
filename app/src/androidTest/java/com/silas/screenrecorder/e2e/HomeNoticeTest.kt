package com.silas.screenrecorder.e2e

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.silas.screenrecorder.MainActivity
import com.silas.screenrecorder.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeNoticeTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test
    fun the_home_warns_that_protected_content_may_record_black() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext

        ActivityScenario.launch<MainActivity>(MainActivity.homeIntent(context)).use {
            compose.onNodeWithText(context.getString(R.string.home_protected_notice_title)).assertIsDisplayed()
        }
    }
}
