package com.silas.screenrecorder.service

import android.content.Context
import com.silas.screenrecorder.R
import com.silas.screenrecorder.recording.RecordingException

internal fun Throwable.userMessage(context: Context): String =
    when (this) {
        is RecordingException.AudioPermissionMissing -> context.getString(R.string.error_audio_permission)
        is RecordingException.DeviceAudioUnsupported -> context.getString(R.string.error_device_audio_unsupported)
        is RecordingException.AudioCaptureUnavailable -> context.getString(R.string.error_audio_unavailable)
        else -> message ?: context.getString(R.string.error_unknown)
    }
