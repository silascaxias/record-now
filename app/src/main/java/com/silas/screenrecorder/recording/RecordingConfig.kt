package com.silas.screenrecorder.recording

import java.io.File

data class RecordingConfig(
    val output: File,
    val size: CaptureSize,
    val densityDpi: Int,
    val bitrate: Int,
    val audioMode: AudioMode,
)
