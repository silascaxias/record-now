package com.silas.screenrecorder.data

import android.content.Context
import android.os.Environment
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Owns the folder where recordings live; the only place that lists, names or deletes them. */
class RecordingsRepository(
    private val directory: File,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    suspend fun list(): List<Recording> = withContext(io) {
        directory.listFiles { file -> file.isFile && RecordingPaths.isRecordingName(file.name) }
            .orEmpty()
            .map { Recording(it, it.name, it.lastModified(), it.length()) }
            .sortedByDescending { it.lastModified }
    }

    suspend fun delete(recording: Recording): Boolean = withContext(io) { recording.file.delete() }

    /** Creates the folder on demand and returns where the next recording must be written. */
    fun newOutputFile(now: Date = Date()): File {
        directory.mkdirs()
        val stamp = SimpleDateFormat(STAMP_PATTERN, Locale.US).format(now)
        return File(directory, "gravacao_$stamp${RecordingPaths.EXTENSION}")
    }

    companion object {
        private const val STAMP_PATTERN = "yyyyMMdd_HHmmss"

        fun create(context: Context): RecordingsRepository =
            RecordingsRepository(directoryFor(context))

        @JvmStatic
        fun directoryFor(context: Context): File {
            val base = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)
                ?: File(context.filesDir, "movies")
            return File(base, "Recordings")
        }
    }
}
