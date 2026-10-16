package com.silas.screenrecorder.service

import org.junit.Assert.assertEquals
import org.junit.Test

class TileStatePolicyTest {
    @Test
    fun `idle offers to record`() {
        assertEquals(
            TileAppearance(TileAction.Record, active = false, clickable = true),
            TileStatePolicy.appearanceFor(RecordingState.Idle),
        )
    }

    @Test
    fun `starting and saving are busy and ignore taps`() {
        val busy = TileAppearance(TileAction.Busy, active = false, clickable = false)
        assertEquals(busy, TileStatePolicy.appearanceFor(RecordingState.Starting))
        assertEquals(busy, TileStatePolicy.appearanceFor(RecordingState.Saving))
    }

    @Test
    fun `recording and paused are active and offer to stop`() {
        val stop = TileAppearance(TileAction.Stop, active = true, clickable = true)
        assertEquals(stop, TileStatePolicy.appearanceFor(RecordingState.Recording))
        assertEquals(stop, TileStatePolicy.appearanceFor(RecordingState.Paused))
    }
}
