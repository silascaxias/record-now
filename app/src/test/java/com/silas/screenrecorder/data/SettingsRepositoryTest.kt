package com.silas.screenrecorder.data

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
            assertEquals(true, settings.rememberChoices)
            assertEquals(VideoQuality.P720, settings.quality)
            assertEquals(AudioMode.NONE, settings.audioMode)
            assertEquals(true, settings.cleanScreen)
            assertEquals(false, settings.showOverlay)
            assertEquals(ThemeMode.System, settings.themeMode)
            assertEquals(0, settings.countdownSeconds)
            assertEquals(StorageLocation.Public, settings.storageLocation)
            assertEquals(0, settings.autoStopMinutes)
            assertEquals(true, settings.stopOnLowStorage)
            assertEquals(false, settings.chooseContent)
            assertEquals(false, settings.onboardingSeen)
        }

    @Test
    fun `every field survives being written and read back`() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = SettingsRepository(newStore())
            val wanted =
                AppSettings(
                    rememberChoices = false,
                    quality = VideoQuality.NATIVE,
                    audioMode = AudioMode.DEVICE,
                    cleanScreen = false,
                    showOverlay = true,
                    themeMode = ThemeMode.Dark,
                    countdownSeconds = 5,
                    storageLocation = StorageLocation.Private,
                    autoStopMinutes = 30,
                    stopOnLowStorage = false,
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
