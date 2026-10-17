package com.silas.screenrecorder.service

import android.app.Notification
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.silas.screenrecorder.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RecordingResultNotificationTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val notification = RecordingResultNotification(context)

    @Test
    fun it_announces_the_recording_and_offers_to_delete_it() {
        val built = notification.build("Rec_1.mp4", "Gravação salva: Rec_1.mp4")

        val extras = built.extras
        assertEquals(context.getString(R.string.notification_result_title), extras.getString(Notification.EXTRA_TITLE))
        assertEquals("Gravação salva: Rec_1.mp4", extras.getCharSequence(Notification.EXTRA_TEXT).toString())
        assertEquals(listOf(context.getString(R.string.action_delete)), built.actions.map { it.title.toString() })
    }

    @Test
    fun every_recording_has_its_own_notification() {
        assertNotEquals(RecordingResultNotification.idFor("Rec_1.mp4"), RecordingResultNotification.idFor("Rec_2.mp4"))
    }
}
