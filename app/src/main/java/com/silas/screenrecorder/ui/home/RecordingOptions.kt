package com.silas.screenrecorder.ui.home

import com.silas.screenrecorder.data.AppSettings
import com.silas.screenrecorder.recording.AudioMode
import com.silas.screenrecorder.recording.VideoQuality

/** What a recording needs from the user's choices, wherever they come from. */
data class RecordingOptions(
    val quality: VideoQuality,
    val audioMode: AudioMode,
    val overlayVisible: Boolean,
    val chooseContent: Boolean = false,
)

fun HomeUiState.toRecordingOptions() =
    RecordingOptions(
        quality = quality,
        audioMode = audioMode,
        overlayVisible = overlayVisible,
        chooseContent = chooseContent,
    )

/** The saved choices, which are what the Home screen shows. */
fun AppSettings.toRecordingOptions() =
    RecordingOptions(
        quality = quality,
        audioMode = audioMode,
        overlayVisible = showOverlay && !cleanScreen,
        chooseContent = chooseContent,
    )
