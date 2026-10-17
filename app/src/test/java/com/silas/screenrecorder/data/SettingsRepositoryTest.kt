package com.silas.screenrecorder.data

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.silas.screenrecorder.recording.AudioMode
import com.silas.screenrecorder.recording.VideoQuality
import com.silas.screenrecorder.testutil.testDataStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsRepositoryTest {
    @get:Rule val folder = TemporaryFolder()

    private fun TestScope.newStore() = testDataStore(folder)

    @Test
    fun `nothing stored yields the documented defaults`() =
        runTest(UnconfinedTestDispatcher()) {
            val settings = SettingsRepository(newStore()).settings.first()

            assertEquals(AppSettings(), settings)
            assertEquals(VideoQuality.P720, settings.quality)
            assertEquals(AudioMode.NONE, settings.audioMode)
            assertEquals(true, settings.showOverlay)
            assertEquals(ThemeMode.System, settings.themeMode)
            assertEquals(0, settings.countdownSeconds)
            assertEquals(StorageLocation.Public, settings.storageLocation)
            assertEquals(0, settings.autoStopMinutes)
            assertEquals(false, settings.chooseContent)
            assertEquals(false, settings.onboardingSeen)
        }

    @Test
    fun `every field survives being written and read back`() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = SettingsRepository(newStore())
            val wanted =
                AppSettings(
                    quality = VideoQuality.NATIVE,
                    audioMode = AudioMode.DEVICE,
                    showOverlay = false,
                    themeMode = ThemeMode.Dark,
                    countdownSeconds = 5,
                    storageLocation = StorageLocation.Private,
                    autoStopMinutes = 30,
                    chooseContent = true,
                    onboardingSeen = true,
                )

            repository.update { wanted }

            assertEquals(wanted, repository.settings.first())
        }

    @Test
    fun `updating one field keeps the others`() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = SettingsRepository(newStore())
            repository.update { it.copy(quality = VideoQuality.P1080, themeMode = ThemeMode.Light) }

            repository.update { it.copy(countdownSeconds = 3) }

            val settings = repository.settings.first()
            assertEquals(VideoQuality.P1080, settings.quality)
            assertEquals(ThemeMode.Light, settings.themeMode)
            assertEquals(3, settings.countdownSeconds)
        }

    @Test
    fun `the old pair of switches is read as the circle shows only when it is on and the screen is not clean`() =
        runTest(UnconfinedTestDispatcher()) {
            val cleanScreen = booleanPreferencesKey("clean_screen")
            val showOverlay = booleanPreferencesKey("show_overlay")
            val cases = listOf(Triple(true, true, false), Triple(false, true, true), Triple(false, false, false))

            for ((clean, circle, expected) in cases) {
                val store = newStore()
                store.edit {
                    it[cleanScreen] = clean
                    it[showOverlay] = circle
                }

                assertEquals(expected, SettingsRepository(store).settings.first().showOverlay)
            }
        }

    @Test
    fun `the circle is kept after the old switch is forgotten`() =
        runTest(UnconfinedTestDispatcher()) {
            val store = newStore()
            store.edit { it[booleanPreferencesKey("clean_screen")] = true }
            val repository = SettingsRepository(store)

            repository.update { it.copy(showOverlay = true) }

            assertEquals(true, repository.settings.first().showOverlay)
        }

    @Test
    fun `the folder chosen in older versions is ignored`() =
        runTest(UnconfinedTestDispatcher()) {
            val store = newStore()
            store.edit { it[stringPreferencesKey("recordings_folder")] = "content://tree/x" }

            assertEquals(StorageLocation.Public, SettingsRepository(store).settings.first().storageLocation)
        }

    @Test
    fun `stored values that no longer make sense fall back to the defaults`() =
        runTest(UnconfinedTestDispatcher()) {
            val store = newStore()
            store.edit {
                it[stringPreferencesKey("quality")] = "8K"
                it[stringPreferencesKey("audio_mode")] = "SURROUND"
                it[stringPreferencesKey("theme_mode")] = "Sepia"
                it[stringPreferencesKey("storage_location")] = "Cloud"
            }

            val settings = SettingsRepository(store).settings.first()

            assertEquals(VideoQuality.P720, settings.quality)
            assertEquals(AudioMode.NONE, settings.audioMode)
            assertEquals(ThemeMode.System, settings.themeMode)
            assertEquals(StorageLocation.Public, settings.storageLocation)
        }

    @Test
    fun `only the offered countdown lengths are accepted`() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = SettingsRepository(newStore())

            for (seconds in listOf(0, 3, 5)) {
                repository.update { it.copy(countdownSeconds = seconds) }
                assertEquals(seconds, repository.settings.first().countdownSeconds)
            }

            repository.update { it.copy(countdownSeconds = 7) }
            assertEquals(0, repository.settings.first().countdownSeconds)
        }

    @Test
    fun `only the offered auto stop lengths are accepted`() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = SettingsRepository(newStore())

            for (minutes in AppSettings.AUTO_STOP_OPTIONS) {
                repository.update { it.copy(autoStopMinutes = minutes) }
                assertEquals(minutes, repository.settings.first().autoStopMinutes)
            }

            repository.update { it.copy(autoStopMinutes = 7) }
            assertEquals(0, repository.settings.first().autoStopMinutes)
        }
}
