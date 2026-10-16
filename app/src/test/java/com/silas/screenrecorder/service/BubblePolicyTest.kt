package com.silas.screenrecorder.service

import org.junit.Assert.assertEquals
import org.junit.Test

class BubblePolicyTest {
    @Test
    fun `the bubble is visible between recordings whatever the overlay choice`() {
        assertEquals(BubbleMode.Visible(RecordingState.Idle), BubblePolicy.modeFor(RecordingState.Idle, false))
        assertEquals(BubbleMode.Visible(RecordingState.Idle), BubblePolicy.modeFor(RecordingState.Idle, true))
    }

    @Test
    fun `the bubble is hidden while a recording starts and while it is saved`() {
        assertEquals(BubbleMode.Hidden, BubblePolicy.modeFor(RecordingState.Starting, true))
        assertEquals(BubbleMode.Hidden, BubblePolicy.modeFor(RecordingState.Saving, true))
    }

    @Test
    fun `a clean screen recording hides the bubble`() {
        assertEquals(BubbleMode.Hidden, BubblePolicy.modeFor(RecordingState.Recording, false))
        assertEquals(BubbleMode.Hidden, BubblePolicy.modeFor(RecordingState.Paused, false))
    }

    @Test
    fun `a recording with the floating button keeps the bubble in its recording state`() {
        assertEquals(BubbleMode.Visible(RecordingState.Recording), BubblePolicy.modeFor(RecordingState.Recording, true))
        assertEquals(BubbleMode.Visible(RecordingState.Paused), BubblePolicy.modeFor(RecordingState.Paused, true))
    }
}
