package com.silas.screenrecorder.ui.home

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.silas.screenrecorder.R
import com.silas.screenrecorder.recording.AudioMode
import com.silas.screenrecorder.recording.VideoQuality
import com.silas.screenrecorder.service.RecordingState

@StringRes
internal fun VideoQuality.titleRes(): Int =
    when (this) {
        VideoQuality.P720 -> R.string.quality_720p
        VideoQuality.P1080 -> R.string.quality_1080p
        VideoQuality.NATIVE -> R.string.quality_native
    }

@StringRes
internal fun VideoQuality.noteRes(): Int =
    when (this) {
        VideoQuality.P720 -> R.string.quality_720p_note
        VideoQuality.P1080 -> R.string.quality_1080p_note
        VideoQuality.NATIVE -> R.string.quality_native_note
    }

@StringRes
internal fun AudioMode.titleRes(): Int =
    when (this) {
        AudioMode.NONE -> R.string.audio_none
        AudioMode.MIC -> R.string.audio_mic
        AudioMode.DEVICE -> R.string.audio_device
        AudioMode.BOTH -> R.string.audio_both
    }

@StringRes
internal fun AudioMode.descriptionRes(): Int =
    when (this) {
        AudioMode.NONE -> R.string.audio_none_description
        AudioMode.MIC -> R.string.audio_mic_description
        AudioMode.DEVICE -> R.string.audio_device_description
        AudioMode.BOTH -> R.string.audio_both_description
    }

@DrawableRes
internal fun AudioMode.iconRes(): Int =
    when (this) {
        AudioMode.NONE -> R.drawable.ic_volume_off
        AudioMode.MIC -> R.drawable.ic_mic
        AudioMode.DEVICE -> R.drawable.ic_volume_up
        AudioMode.BOTH -> R.drawable.ic_mic
    }

/** Null while idle: the status line only appears during a recording. */
@StringRes
internal fun RecordingState.statusRes(): Int? =
    when (this) {
        RecordingState.Idle -> null
        RecordingState.Starting -> R.string.status_starting
        RecordingState.Recording -> R.string.status_recording
        RecordingState.Paused -> R.string.status_paused
        RecordingState.Saving -> R.string.status_saving
    }
