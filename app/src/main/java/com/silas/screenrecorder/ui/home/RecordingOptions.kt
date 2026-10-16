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

/** Choices the user asked not to remember fall back to the defaults, as the Home screen does. */
fun AppSettings.toRecordingOptions(): RecordingOptions {
    val effective = if (rememberChoices) this else AppSettings()
    return RecordingOptions(
        quality = effective.quality,
        audioMode = effective.audioMode,
        overlayVisible = effective.showOverlay && !effective.cleanScreen,
        chooseContent = effective.chooseContent,
    )
}
