package com.silas.screenrecorder.e2e

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.silas.screenrecorder.R
import com.silas.screenrecorder.e2e.support.BubbleRobot
import com.silas.screenrecorder.e2e.support.E2ERule
import com.silas.screenrecorder.e2e.support.RecordingsAssert
import com.silas.screenrecorder.e2e.support.waitUntil
import com.silas.screenrecorder.service.RecordingState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RecordingFlowTest {
    @get:Rule val e2e = E2ERule()

    private lateinit var robot: BubbleRobot

    @Before
    fun setUp() {
        robot = BubbleRobot(e2e.device, e2e.context)
    }

    @Test
    fun a_clean_screen_recording_hides_the_bubble_and_saves_a_video() {
        e2e.configure { it.copy(cleanScreen = true, showOverlay = false) }
        openBubble()

        robot.startRecordingFromBubble()

        assertTrue(robot.awaitState(RecordingState.Recording))
        assertTrue(robot.awaitBubbleGone())
        recordAMovingScreen()
        e2e.stopRecording()
        assertTrue(robot.awaitState(RecordingState.Idle))
        robot.awaitBubble()
        assertASavedVideo()
    }

    @Test
    fun a_recording_with_the_floating_button_can_be_paused_resumed_and_stopped_from_the_bubble() {
        useFloatingButton()
        openBubble()

        robot.startRecordingFromBubble()

        assertTrue(robot.awaitState(RecordingState.Recording))
        robot.expandBubble(R.string.overlay_pause_description)
        robot.tapAction(R.string.overlay_pause_description)
        assertTrue(robot.awaitState(RecordingState.Paused))

        robot.expandBubble(R.string.overlay_resume_description)
        robot.tapAction(R.string.overlay_resume_description)
        assertTrue(robot.awaitState(RecordingState.Recording))

        recordForAWhile()
        robot.expandBubble(R.string.overlay_stop_description)
        robot.tapAction(R.string.overlay_stop_description)
        assertTrue(robot.awaitState(RecordingState.Idle))
        robot.awaitBubble()
        assertASavedVideo()
    }

    @Test
    fun while_recording_the_bubble_offers_no_settings_and_the_app_icon_does_not_open_the_home() {
        useFloatingButton()
        openBubble()
        robot.startRecordingFromBubble()
        assertTrue(robot.awaitState(RecordingState.Recording))

        robot.expandBubble(R.string.overlay_stop_description)

        assertFalse(robot.hasAction(R.string.overlay_settings_description, SHORT_WAIT_MS))
        robot.openApp()
        assertFalse(robot.isHomeShown(timeoutMs = SHORT_WAIT_MS))
        // The bubble steps aside while the app flashes by and comes back closed.
        robot.expandBubble(R.string.overlay_stop_description)
        robot.tapAction(R.string.overlay_stop_description)
        assertTrue(robot.awaitState(RecordingState.Idle))
    }

    @Test
    fun dragging_the_bubble_onto_the_status_bar_while_recording_does_not_close_it() {
        useFloatingButton()
        openBubble()
        robot.startRecordingFromBubble()
        assertTrue(robot.awaitState(RecordingState.Recording))

        robot.dragBubbleToTopEdge()

        assertFalse(robot.awaitBubbleGone(timeoutMs = SHORT_WAIT_MS))
        assertTrue(e2e.isServiceRunning(BUBBLE_SERVICE))
        assertTrue(robot.awaitState(RecordingState.Recording, timeoutMs = SHORT_WAIT_MS))
    }

    @Test
    fun the_bubble_leaves_during_the_countdown_and_returns_once_recording() {
        e2e.configure { it.copy(countdownSeconds = COUNTDOWN_SECONDS) }
        useFloatingButton()
        openBubble()

        robot.startRecordingFromBubble()

        assertTrue(robot.awaitBubbleGone())
        assertTrue(robot.awaitState(RecordingState.Recording))
        robot.awaitBubble()
        robot.expandBubble(R.string.overlay_stop_description)
        robot.tapAction(R.string.overlay_stop_description)
        assertTrue(robot.awaitState(RecordingState.Idle))
    }

    private fun openBubble() {
        robot.openApp()
        robot.awaitBubble()
    }

    private fun useFloatingButton() {
        e2e.configure { it.copy(cleanScreen = false, showOverlay = true) }
    }

    /** Capture only produces frames when the screen changes, so a clean screen needs something to move. */
    private fun recordAMovingScreen() {
        e2e.device.openNotification()
        recordForAWhile()
        e2e.shell("cmd statusbar collapse")
        recordForAWhile()
    }

    private fun recordForAWhile() {
        SystemClock.sleep(RECORDING_LENGTH_MS)
    }

    private fun assertASavedVideo() {
        val context = e2e.context
        assertTrue(waitUntil(SAVE_TIMEOUT_MS) { RecordingsAssert.recordings(context).isNotEmpty() })
        val recordings = RecordingsAssert.recordings(context)
        assertEquals(1, recordings.size)
        assertTrue(recordings.single().length() > 0)
        assertTrue(RecordingsAssert.durationMs(recordings.single()) > 0)
    }

    private companion object {
        const val SHORT_WAIT_MS = 2_000L
        const val RECORDING_LENGTH_MS = 2_000L
        const val SAVE_TIMEOUT_MS = 10_000L
        const val COUNTDOWN_SECONDS = 3
        const val BUBBLE_SERVICE = "BubbleService"
    }
}
