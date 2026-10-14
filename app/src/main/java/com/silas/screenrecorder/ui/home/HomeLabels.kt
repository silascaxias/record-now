package com.silas.screenrecorder.ui.home

import androidx.annotation.StringRes
import com.silas.screenrecorder.R
import com.silas.screenrecorder.recording.AudioMode
import com.silas.screenrecorder.recording.VideoQuality
import com.silas.screenrecorder.service.RecordingState

@StringRes
internal fun VideoQuality.labelRes(): Int = when (this) {
    VideoQuality.P720 -> R.string.quality_720p
    VideoQuality.P1080 -> R.string.quality_1080p
    VideoQuality.NATIVE -> R.string.quality_native
}

@StringRes
internal fun AudioMode.labelRes(): Int = when (this) {
    AudioMode.NONE -> R.string.audio_none
    AudioMode.MIC -> R.string.audio_mic
    AudioMode.DEVICE -> R.string.audio_device
}

@StringRes
internal fun RecordingState.statusRes(): Int = when (this) {
    RecordingState.Idle -> R.string.status_idle
    RecordingState.Recording -> R.string.status_recording
    RecordingState.Paused -> R.string.status_paused
}
