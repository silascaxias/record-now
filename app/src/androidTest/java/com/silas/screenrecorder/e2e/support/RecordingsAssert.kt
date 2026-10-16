package com.silas.screenrecorder.e2e.support

import android.content.Context
import android.media.MediaMetadataRetriever
import com.silas.screenrecorder.data.AppFolderStore
import com.silas.screenrecorder.data.RecordingPaths
import java.io.File

/** Looks at the recordings in the app's default folder, where tests always save them. */
object RecordingsAssert {
    fun clear(context: Context) {
        AppFolderStore.defaultDirectory(context).deleteRecursively()
    }

    fun recordings(context: Context): List<File> =
        AppFolderStore.defaultDirectory(context)
            .listFiles { file -> RecordingPaths.isRecordingName(file.name) }
            .orEmpty()
            .toList()

    fun durationMs(file: File): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong() ?: 0L
        } finally {
            retriever.release()
        }
    }
}
