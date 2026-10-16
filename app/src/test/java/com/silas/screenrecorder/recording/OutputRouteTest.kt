package com.silas.screenrecorder.recording

import android.media.AudioDeviceInfo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OutputRouteTest {
    private val speaker = AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
    private val wiredHeadphones = AudioDeviceInfo.TYPE_WIRED_HEADPHONES
    private val bluetooth = AudioDeviceInfo.TYPE_BLUETOOTH_A2DP

    @Test
    fun `media that goes to the speaker is not kept out of the room`() {
        assertFalse(OutputRoute.routeAvoidsSpeaker(listOf(speaker)))
    }

    @Test
    fun `media that goes to the earpiece is not kept out of the room`() {
        assertFalse(OutputRoute.routeAvoidsSpeaker(listOf(AudioDeviceInfo.TYPE_BUILTIN_EARPIECE)))
    }

    @Test
    fun `media that goes to headphones is kept out of the room`() {
        assertTrue(OutputRoute.routeAvoidsSpeaker(listOf(wiredHeadphones)))
        assertTrue(OutputRoute.routeAvoidsSpeaker(listOf(bluetooth)))
    }

    @Test
    fun `media that goes to the speaker as well as to headphones still reaches the room`() {
        assertFalse(OutputRoute.routeAvoidsSpeaker(listOf(wiredHeadphones, speaker)))
    }

    @Test
    fun `no route at all is not taken as safe`() {
        assertFalse(OutputRoute.routeAvoidsSpeaker(emptyList()))
    }

    @Test
    fun `headphones among the connected outputs are found before the route can be asked for`() {
        assertTrue(OutputRoute.headphonesAmong(listOf(speaker, bluetooth)))
        assertFalse(OutputRoute.headphonesAmong(listOf(speaker, AudioDeviceInfo.TYPE_HDMI)))
        assertFalse(OutputRoute.headphonesAmong(emptyList()))
    }
}
