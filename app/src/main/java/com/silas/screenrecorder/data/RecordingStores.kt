package com.silas.screenrecorder.data

import android.content.Context
import android.os.Build
import android.os.Environment
import kotlinx.coroutines.flow.first
import java.io.File

/** Knows the places recordings can be kept and which of them the settings say new ones go to. */
class RecordingStores(
    private val context: Context,
    private val settings: SettingsRepository,
) {
    /** The folder of the app: the private place, and where a recording goes when the chosen place fails. */
    val appFolder: AppFolderStore = AppFolderStore(AppFolderStore.defaultDirectory(context))

    /** The public Movies/RecordNow folder where Android allows it (10 and up); older versions only have [appFolder]. */
    private val publicFolder: RecordingStore? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStoreRecordingStore(context, pendingDirectory(context), File(context.filesDir, METADATA_DIRECTORY))
        } else {
            null
        }

    /** Where new recordings go. */
    suspend fun current(): RecordingStore =
        when (settings.settings.first().storageLocation) {
            StorageLocation.Public -> publicFolder ?: appFolder
            StorageLocation.Private -> appFolder
        }

    /** Every place that may hold recordings, the current one first: what was recorded before a change of place stays visible. */
    suspend fun readable(): List<RecordingStore> = listOfNotNull(current(), publicFolder, appFolder).distinct()

    private fun pendingDirectory(context: Context): File {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: File(context.filesDir, "movies")
        return File(base, PENDING_DIRECTORY)
    }

    private companion object {
        const val PENDING_DIRECTORY = "pending"
        const val METADATA_DIRECTORY = "recording-meta"
    }
}
