package com.silas.screenrecorder.ui.home

import com.silas.screenrecorder.data.AppSettings
import com.silas.screenrecorder.recording.AudioMode
import com.silas.screenrecorder.recording.VideoQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordingOptionsTest {
    @Test
    fun `the home state hands over its quality, audio and overlay`() {
        val state =
            HomeUiState(
                quality = VideoQuality.P1080,
                audioMode = AudioMode.MIC,
                showOverlay = true,
                cleanScreen = false,
            )

        assertEquals(
            RecordingOptions(VideoQuality.P1080, AudioMode.MIC, overlayVisible = true),
            state.toRecordingOptions(),
        )
    }

    @Test
    fun `remembered settings are used as they are`() {
        val settings =
            AppSettings(
                rememberChoices = true,
                quality = VideoQuality.P1080,
                audioMode = AudioMode.MIC,
                showOverlay = true,
                cleanScreen = false,
            )

        assertEquals(
            RecordingOptions(VideoQuality.P1080, AudioMode.MIC, overlayVisible = true),
            settings.toRecordingOptions(),
        )
    }

    @Test
    fun `settings that are not remembered give the defaults`() {
        val settings =
            AppSettings(
                rememberChoices = false,
                quality = VideoQuality.P1080,
                audioMode = AudioMode.MIC,
                showOverlay = true,
                cleanScreen = false,
            )

        assertEquals(AppSettings().toRecordingOptions(), settings.toRecordingOptions())
    }

    @Test
    fun `the choice of content follows the state and the remembered settings`() {
        assertTrue(HomeUiState(chooseContent = true).toRecordingOptions().chooseContent)
        assertTrue(AppSettings(rememberChoices = true, chooseContent = true).toRecordingOptions().chooseContent)
        assertFalse(AppSettings(rememberChoices = false, chooseContent = true).toRecordingOptions().chooseContent)
    }

    @Test
    fun `the overlay is hidden while the screen is clean`() {
        assertFalse(AppSettings(showOverlay = true, cleanScreen = true).toRecordingOptions().overlayVisible)
    }

    @Test
    fun `the overlay needs both the option and a screen that is not clean`() {
        assertTrue(AppSettings(showOverlay = true, cleanScreen = false).toRecordingOptions().overlayVisible)
        assertFalse(AppSettings(showOverlay = false, cleanScreen = false).toRecordingOptions().overlayVisible)
    }
}
