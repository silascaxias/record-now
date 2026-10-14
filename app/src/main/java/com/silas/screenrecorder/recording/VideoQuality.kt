package com.silas.screenrecorder.recording

/** Capture presets. A null [maxSide] means "use the real display size". */
enum class VideoQuality(val maxSide: Int?, val bitrate: Int) {
    P720(maxSide = 1280, bitrate = 5_000_000),
    P1080(maxSide = 1920, bitrate = 8_000_000),
    NATIVE(maxSide = null, bitrate = 12_000_000),
}
