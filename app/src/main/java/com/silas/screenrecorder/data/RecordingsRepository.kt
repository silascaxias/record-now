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
 * Lists the recordings of every place that holds some, deletes each one in the place it is kept, and stores new
 * ones in the current place. If the current place cannot take a finished recording it goes to [fallbackStore],
 * so the video is never lost.
 */
class RecordingsRepository(
    private val currentStore: suspend () -> RecordingStore,
    private val fallbackStore: RecordingStore,
    /** Every place to read from; by default only the current one. */
    private val readStores: suspend () -> List<RecordingStore> = { listOf(currentStore()) },
) {
    /** @throws FolderUnavailableException when none of the places can be read. */
    suspend fun list(): List<Recording> {
        val stores = readStores()
        val failures = mutableListOf<FolderUnavailableException>()
        val recordings =
            stores.flatMap { store ->
                try {
                    store.list().map { it.copy(metadata = store.metadata(it)) }
                } catch (unavailable: FolderUnavailableException) {
                    failures += unavailable
                    emptyList()
                }
            }
        if (stores.isNotEmpty() && failures.size == stores.size) throw failures.first()
        return recordings.sortedByDescending { it.lastModified }
    }

    suspend fun delete(recording: Recording): Boolean =
        (readStores().firstOrNull { it.owns(recording) } ?: currentStore()).delete(recording)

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

        /** Keeps new recordings where the settings say and lists every place, falling back to the app folder. */
        fun create(context: Context): RecordingsRepository {
            val appContext = context.applicationContext
            val stores = RecordingStores(appContext, SettingsRepository.create(appContext))
            return RecordingsRepository(
                currentStore = stores::current,
                fallbackStore = stores.appFolder,
                readStores = stores::readable,
            )
        }
    }
}
