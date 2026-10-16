package com.silas.screenrecorder.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.io.File
import java.util.Date

/** How a finished recording ended up being stored. */
sealed interface PublishOutcome {
    data class Saved(val name: String) : PublishOutcome

    /** The chosen folder failed, so the recording was kept in the app's own folder instead. */
    data class SavedInDefaultFolder(val name: String) : PublishOutcome

    /** Nothing could store it; the temporary file is left where it was. */
    data object NotSaved : PublishOutcome
}

/**
 * Lists, deletes and stores recordings in whichever folder is current. If the current folder
 * cannot take a finished recording it goes to [fallbackStore] so the video is never lost.
 */
class RecordingsRepository(
    private val currentStore: suspend () -> RecordingStore,
    private val fallbackStore: RecordingStore,
) {
    /** @throws FolderUnavailableException when the current folder cannot be read. */
    suspend fun list(): List<Recording> {
        val store = currentStore()
        return store.list()
            .map { it.copy(metadata = store.metadata(it)) }
            .sortedByDescending { it.lastModified }
    }

    suspend fun delete(recording: Recording): Boolean = currentStore().delete(recording)

    suspend fun storage(): StorageInfo? = currentStore().storage()

    suspend fun newTemporaryFile(now: Date = Date()): File = currentStore().newTemporaryFile(now)

    suspend fun publish(
        temporary: File,
        metadata: RecordingMetadata,
    ): PublishOutcome {
        val store = currentStore()
        try {
            return PublishOutcome.Saved(store.publish(temporary, metadata))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            if (store.isDefault) return PublishOutcome.NotSaved
        }
        return try {
            PublishOutcome.SavedInDefaultFolder(fallbackStore.publish(temporary, metadata))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            PublishOutcome.NotSaved
        }
    }

    companion object {
        /** A repository that only knows one folder of the app. */
        fun forFolder(
            directory: File,
            io: CoroutineDispatcher = Dispatchers.IO,
        ): RecordingsRepository {
            val store = AppFolderStore(directory, io)
            return RecordingsRepository(currentStore = { store }, fallbackStore = store)
        }

        /** Follows the folder chosen in the settings, falling back to the app folder. */
        fun create(context: Context): RecordingsRepository {
            val appContext = context.applicationContext
            val stores = RecordingStores(appContext, SettingsRepository.create(appContext))
            return RecordingsRepository(currentStore = { stores.current() }, fallbackStore = stores.default)
        }
    }
}
