package com.silas.screenrecorder.data

import android.content.Context
import android.os.Environment
import androidx.core.net.toUri
import kotlinx.coroutines.flow.first
import java.io.File

/** Picks the store for the folder currently chosen in the settings. */
class RecordingStores(
    private val context: Context,
    private val settings: SettingsRepository,
) {
    /** The app's own folder: the default, and where a recording goes when the chosen one fails. */
    val default: AppFolderStore = AppFolderStore(AppFolderStore.defaultDirectory(context))

    suspend fun current(): RecordingStore {
        val folder = settings.settings.first().recordingsFolder ?: return default
        return TreeFolderStore(
            context = context,
            treeUri = folder.toUri(),
            pendingDirectory = pendingDirectory(context),
            metadataDirectory = File(context.filesDir, METADATA_DIRECTORY),
        )
    }

    private fun pendingDirectory(context: Context): File {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: File(context.filesDir, "movies")
        return File(base, PENDING_DIRECTORY)
    }

    private companion object {
        const val PENDING_DIRECTORY = "pending"
        const val METADATA_DIRECTORY = "recording-meta"
    }
}
