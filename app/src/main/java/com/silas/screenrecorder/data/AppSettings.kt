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
    /** Where new recordings go; the ones already made stay where they are. */
    val storageLocation: StorageLocation = StorageLocation.Public,
    /** Minutes after which a recording stops by itself; one of [AUTO_STOP_OPTIONS], zero means never. */
    val autoStopMinutes: Int = 0,
    /** Stops a recording before the device runs out of space. */
    val stopOnLowStorage: Boolean = true,
    /** Lets the user pick the app or the whole screen in the system consent (Android 14+). */
    val chooseContent: Boolean = false,
    /** Set once the tutorial that explains the floating bubble has been shown. */
    val onboardingSeen: Boolean = false,
) {
    companion object {
        val COUNTDOWN_OPTIONS = listOf(0, 3, 5)
        val AUTO_STOP_OPTIONS = listOf(0, 5, 15, 30, 60)
    }
}
