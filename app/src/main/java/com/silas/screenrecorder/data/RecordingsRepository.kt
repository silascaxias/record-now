package com.silas.screenrecorder.data

import android.content.Context
import android.os.Environment
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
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
            .map { Recording(it, it.name, it.lastModified(), it.length(), readMetadata(it)) }
            .sortedByDescending { it.lastModified }
    }

    suspend fun delete(recording: Recording): Boolean = withContext(io) {
        recording.file.delete().also { deleted ->
            if (deleted) RecordingMetadata.fileFor(recording.file).delete()
        }
    }

    /** Best effort: a recording without metadata is still a valid recording. */
    fun writeMetadata(video: File, metadata: RecordingMetadata) {
        try {
            RecordingMetadata.fileFor(video).writeText(metadata.serialize())
        } catch (_: IOException) {
            // The video is what matters; the gallery copes with missing metadata.
        }
    }

    /** Creates the folder on demand and returns where the next recording must be written. */
    fun newOutputFile(now: Date = Date()): File {
        directory.mkdirs()
        val stamp = SimpleDateFormat(STAMP_PATTERN, Locale.US).format(now)
        return File(directory, "$NAME_PREFIX$stamp${RecordingPaths.EXTENSION}")
    }

    /** Free and total bytes of the volume holding the recordings. */
    suspend fun storage(): StorageInfo = withContext(io) {
        val probe = generateSequence(directory) { it.parentFile }.firstOrNull { it.exists() } ?: directory
        StorageInfo(freeBytes = probe.usableSpace, totalBytes = probe.totalSpace)
    }

    private fun readMetadata(video: File): RecordingMetadata? = try {
        RecordingMetadata.parse(RecordingMetadata.fileFor(video).readText())
    } catch (_: IOException) {
        null
    }

    companion object {
        private const val NAME_PREFIX = "Gravação_"
        private const val STAMP_PATTERN = "yyyy-MM-dd_HH-mm-ss"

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

data class StorageInfo(val freeBytes: Long, val totalBytes: Long)
