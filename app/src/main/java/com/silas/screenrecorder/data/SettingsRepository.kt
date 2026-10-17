package com.silas.screenrecorder.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

/** One store per file: creating a second one for the same file would fail. */
private val Context.settingsDataStore by preferencesDataStore(name = "settings")

class SettingsRepository(private val dataStore: DataStore<Preferences>) {
    val settings: Flow<AppSettings> =
        dataStore.data
            .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
            .map { it.toSettings() }

    /** Reads, changes and writes the settings as one step, so concurrent updates do not overwrite each other. */
    suspend fun update(transform: (AppSettings) -> AppSettings) {
        dataStore.edit { preferences -> preferences.write(transform(preferences.toSettings())) }
    }

    private fun Preferences.toSettings(): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            quality = this[QUALITY].toEnum() ?: defaults.quality,
            audioMode = this[AUDIO_MODE].toEnum() ?: defaults.audioMode,
            showOverlay = showOverlay(defaults.showOverlay),
            themeMode = this[THEME_MODE].toEnum() ?: defaults.themeMode,
            countdownSeconds =
                this[COUNTDOWN_SECONDS]?.takeIf { it in AppSettings.COUNTDOWN_OPTIONS }
                    ?: defaults.countdownSeconds,
            storageLocation = this[STORAGE_LOCATION].toEnum() ?: defaults.storageLocation,
            autoStopMinutes =
                this[AUTO_STOP_MINUTES]?.takeIf { it in AppSettings.AUTO_STOP_OPTIONS }
                    ?: defaults.autoStopMinutes,
            chooseContent = this[CHOOSE_CONTENT] ?: defaults.chooseContent,
            onboardingSeen = this[ONBOARDING_SEEN] ?: defaults.onboardingSeen,
        )
    }

    /** Reads the old pair of switches the way the app used them: the circle shows only when it is on and the screen is not clean. */
    private fun Preferences.showOverlay(default: Boolean): Boolean {
        val cleanScreen = this[LEGACY_CLEAN_SCREEN] ?: return this[SHOW_OVERLAY] ?: default
        return (this[SHOW_OVERLAY] ?: false) && !cleanScreen
    }

    private fun MutablePreferences.write(settings: AppSettings) {
        this[QUALITY] = settings.quality.name
        this[AUDIO_MODE] = settings.audioMode.name
        this[SHOW_OVERLAY] = settings.showOverlay
        this[THEME_MODE] = settings.themeMode.name
        this[COUNTDOWN_SECONDS] = settings.countdownSeconds
        this[AUTO_STOP_MINUTES] = settings.autoStopMinutes
        this[CHOOSE_CONTENT] = settings.chooseContent
        this[ONBOARDING_SEEN] = settings.onboardingSeen
        this[STORAGE_LOCATION] = settings.storageLocation.name
        remove(LEGACY_RECORDINGS_FOLDER)
        remove(LEGACY_REMEMBER_CHOICES)
        remove(LEGACY_CLEAN_SCREEN)
        remove(LEGACY_STOP_ON_LOW_STORAGE)
    }

    private inline fun <reified E : Enum<E>> String?.toEnum(): E? =
        this?.let { name -> enumValues<E>().firstOrNull { it.name == name } }

    companion object {
        /** The switch that turned off keeping the choices of the Home screen; they are always kept now. */
        private val LEGACY_REMEMBER_CHOICES = booleanPreferencesKey("remember_choices")
        private val QUALITY = stringPreferencesKey("quality")
        private val AUDIO_MODE = stringPreferencesKey("audio_mode")
        /** Used to be a switch of its own, the opposite of the floating circle; it is folded into [SHOW_OVERLAY]. */
        private val LEGACY_CLEAN_SCREEN = booleanPreferencesKey("clean_screen")
        private val SHOW_OVERLAY = booleanPreferencesKey("show_overlay")
        private val THEME_MODE = stringPreferencesKey("theme_mode")
        private val COUNTDOWN_SECONDS = intPreferencesKey("countdown_seconds")
        private val STORAGE_LOCATION = stringPreferencesKey("storage_location")

        /** The folder chosen in older versions, which could be any folder; it is forgotten. */
        private val LEGACY_RECORDINGS_FOLDER = stringPreferencesKey("recordings_folder")
        private val AUTO_STOP_MINUTES = intPreferencesKey("auto_stop_minutes")

        /** Stopping a recording that is about to fill the storage is not optional anymore. */
        private val LEGACY_STOP_ON_LOW_STORAGE = booleanPreferencesKey("stop_on_low_storage")
        private val CHOOSE_CONTENT = booleanPreferencesKey("choose_content")
        private val ONBOARDING_SEEN = booleanPreferencesKey("onboarding_seen")

        fun create(context: Context): SettingsRepository =
            SettingsRepository(context.applicationContext.settingsDataStore)
    }
}
