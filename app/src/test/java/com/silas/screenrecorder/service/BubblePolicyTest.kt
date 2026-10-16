package com.silas.screenrecorder.service

import org.junit.Assert.assertEquals
import org.junit.Test

class BubblePolicyTest {
    private fun mode(
        state: RecordingState,
        overlayRequested: Boolean = false,
        appScreenOpen: Boolean = false,
    ) = BubblePolicy.modeFor(state, overlayRequested, appScreenOpen)

    @Test
    fun `the bubble is visible between recordings whatever the overlay choice`() {
        assertEquals(BubbleMode.Visible(RecordingState.Idle), mode(RecordingState.Idle, overlayRequested = false))
        assertEquals(BubbleMode.Visible(RecordingState.Idle), mode(RecordingState.Idle, overlayRequested = true))
    }

    @Test
    fun `the bubble is hidden while a recording starts and while it is saved`() {
        assertEquals(BubbleMode.Hidden, mode(RecordingState.Starting, overlayRequested = true))
        assertEquals(BubbleMode.Hidden, mode(RecordingState.Saving, overlayRequested = true))
    }

    @Test
    fun `a clean screen recording hides the bubble`() {
        assertEquals(BubbleMode.Hidden, mode(RecordingState.Recording, overlayRequested = false))
        assertEquals(BubbleMode.Hidden, mode(RecordingState.Paused, overlayRequested = false))
    }

    @Test
    fun `a recording with the floating button keeps the bubble in its recording state`() {
        assertEquals(
            BubbleMode.Visible(RecordingState.Recording),
            mode(RecordingState.Recording, overlayRequested = true),
        )
        assertEquals(BubbleMode.Visible(RecordingState.Paused), mode(RecordingState.Paused, overlayRequested = true))
    }

    @Test
    fun `an open screen of the app hides the bubble in every state`() {
        for (state in RecordingState.entries) {
            assertEquals(BubbleMode.Hidden, mode(state, overlayRequested = true, appScreenOpen = true))
        }
    }

    @Test
    fun `the bubble returns once the app screens are gone`() {
        assertEquals(BubbleMode.Visible(RecordingState.Idle), mode(RecordingState.Idle, appScreenOpen = false))
    }
}
