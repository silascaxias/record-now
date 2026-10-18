package com.silas.screenrecorder.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.silas.screenrecorder.R
import com.silas.screenrecorder.e2e.support.BubbleRobot
import com.silas.screenrecorder.e2e.support.E2ERule
import com.silas.screenrecorder.e2e.support.waitUntil
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BubbleBehaviorTest {
    @get:Rule val e2e = E2ERule()

    private lateinit var robot: BubbleRobot

    @Before
    fun setUp() {
        robot = BubbleRobot(e2e.device, e2e.context)
    }

    @Test
    fun opening_the_app_shows_the_bubble_instead_of_the_home() {
        robot.openApp()

        robot.awaitBubble()
        assertTrue(robot.hasNotificationTitle(R.string.bubble_notification_title))
        assertFalse(robot.isHomeShown(timeoutMs = SHORT_WAIT_MS))
    }

    @Test
    fun tapping_the_idle_bubble_offers_record_and_settings_only() {
        robot.openApp()
        robot.awaitBubble()

        robot.expandBubble(R.string.overlay_record_description)

        assertTrue(robot.hasAction(R.string.overlay_settings_description))
        assertFalse(robot.hasAction(R.string.overlay_pause_description, SHORT_WAIT_MS))
        assertFalse(robot.hasAction(R.string.overlay_stop_description, SHORT_WAIT_MS))
    }

    @Test
    fun the_settings_action_opens_the_home_and_the_bubble_returns_when_the_app_leaves_the_screen() {
        robot.openApp()
        robot.awaitBubble()
        robot.expandBubble(R.string.overlay_settings_description)

        robot.tapAction(R.string.overlay_settings_description)

        assertTrue(robot.isHomeShown())
        assertTrue(robot.awaitBubbleGone())
        e2e.device.pressHome()
        robot.awaitBubble()
    }

    @Test
    fun dragging_the_idle_bubble_onto_the_status_bar_closes_it() {
        robot.openApp()
        robot.awaitBubble()

        robot.dragBubbleToTopEdge()

        assertTrue(robot.awaitBubbleGone())
        assertTrue(waitUntil(BubbleRobot.UI_TIMEOUT_MS) { !e2e.isServiceRunning(BUBBLE_SERVICE) })
    }

    @Test
    fun dragging_the_idle_bubble_onto_the_navigation_bar_closes_it() {
        robot.openApp()
        robot.awaitBubble()

        robot.dragBubbleToBottomEdge()

        assertTrue(robot.awaitBubbleGone())
        assertTrue(waitUntil(BubbleRobot.UI_TIMEOUT_MS) { !e2e.isServiceRunning(BUBBLE_SERVICE) })
    }

    @Test
    fun releasing_the_bubble_away_from_the_edges_keeps_it_open() {
        robot.openApp()
        robot.awaitBubble()

        robot.dragBubbleToMiddle()

        assertFalse(robot.awaitBubbleGone(timeoutMs = SHORT_WAIT_MS))
        assertTrue(e2e.isServiceRunning(BUBBLE_SERVICE))
    }

    @Test
    fun the_close_action_of_the_notification_removes_the_bubble() {
        robot.openApp()
        robot.awaitBubble()

        robot.tapNotificationAction(R.string.action_close, R.string.bubble_notification_title)

        assertTrue(robot.awaitBubbleGone())
        assertTrue(waitUntil(BubbleRobot.UI_TIMEOUT_MS) { !e2e.isServiceRunning(BUBBLE_SERVICE) })
    }

    @Test
    fun without_the_overlay_permission_the_app_falls_back_to_the_home() {
        e2e.allowOverlay(false)

        robot.openApp()
        // The Home waits for the permission screen, so going back before it is up would close the app.
        assertTrue(robot.awaitPermissionScreen())
        e2e.device.pressBack()

        assertTrue(robot.isHomeShown())
        assertFalse(robot.isBubbleShown())
    }

    private companion object {
        const val SHORT_WAIT_MS = 2_000L
        const val BUBBLE_SERVICE = "BubbleService"
    }
}
