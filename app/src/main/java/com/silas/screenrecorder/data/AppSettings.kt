package com.silas.screenrecorder.data

import com.silas.screenrecorder.recording.AudioMode
import com.silas.screenrecorder.recording.VideoQuality

enum class ThemeMode {
    System,
    Light,
    Dark,
    ;

    fun isDark(systemIsDark: Boolean): Boolean =
        when (this) {
            System -> systemIsDark
            Light -> false
            Dark -> true
        }
}

/** Everything the user can configure; the defaults are what a fresh install uses. */
data class AppSettings(
    /** When on, the quality, audio and screen options below are restored on the next launch. */
    val rememberChoices: Boolean = true,
    val quality: VideoQuality = VideoQuality.P720,
    val audioMode: AudioMode = AudioMode.NONE,
    val cleanScreen: Boolean = true,
    val showOverlay: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.System,
    /** Seconds to wait before recording starts; one of [COUNTDOWN_OPTIONS]. */
    val countdownSeconds: Int = 0,
    /** Tree URI (as text) of the folder chosen for recordings; null means the default folder. */
    val recordingsFolder: String? = null,
) {
    companion object {
        val COUNTDOWN_OPTIONS = listOf(0, 3, 5)
    }
}
