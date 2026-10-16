package com.silas.screenrecorder.ui.gallery

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.silas.screenrecorder.R
import com.silas.screenrecorder.recording.AudioMode
import com.silas.screenrecorder.recording.VideoQuality

@StringRes
internal fun VideoQuality.galleryLabelRes(): Int =
    when (this) {
        VideoQuality.P720 -> R.string.quality_720p
        VideoQuality.P1080 -> R.string.quality_1080p
        VideoQuality.NATIVE -> R.string.gallery_quality_native
    }

@StringRes
internal fun AudioMode.galleryLabelRes(): Int =
    when (this) {
        AudioMode.NONE -> R.string.audio_none
        AudioMode.MIC -> R.string.gallery_audio_mic
        AudioMode.DEVICE -> R.string.audio_device
        AudioMode.BOTH -> R.string.gallery_audio_both
    }

@DrawableRes
internal fun AudioMode.galleryIconRes(): Int =
    if (this == AudioMode.NONE) R.drawable.ic_volume_off else R.drawable.ic_volume_up

@StringRes
internal fun RecordingSort.labelRes(): Int =
    when (this) {
        RecordingSort.Newest -> R.string.sort_newest
        RecordingSort.Oldest -> R.string.sort_oldest
        RecordingSort.Largest -> R.string.sort_largest
        RecordingSort.Smallest -> R.string.sort_smallest
    }
