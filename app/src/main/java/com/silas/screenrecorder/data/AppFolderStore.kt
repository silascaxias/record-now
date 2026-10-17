package com.silas.screenrecorder.data

import android.content.Context
import android.os.Environment
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.Date

/** Recordings kept in a folder of the app, next to a small file with each one's metadata. */
class AppFolderStore(
    private val directory: File,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    override val isDefault: Boolean = true,
) : RecordingStore {
    override fun owns(recording: Recording): Boolean = !recording.isDocument()

    override suspend fun list(): List<Recording> =
        withContext(io) {
            directory.listFiles { file -> file.isFile && RecordingPaths.isRecordingName(file.name) }
                .orEmpty()
                .map {
                    Recording(
                        id = it.path,
                        name = it.name,
                        lastModified = it.lastModified(),
                        sizeBytes = it.length(),
                    )
                }
        }

    override suspend fun metadata(recording: Recording): RecordingMetadata? =
        withContext(io) {
            try {
                RecordingMetadata.parse(RecordingMetadata.fileFor(File(recording.id)).readText())
            } catch (_: IOException) {
                null
            }
        }

    override suspend fun delete(recording: Recording): Boolean =
        withContext(io) {
            val file = File(recording.id)
            file.delete().also { deleted ->
                if (deleted) RecordingMetadata.fileFor(file).delete()
            }
        }

    override suspend fun storage(): StorageInfo =
        withContext(io) {
            val probe = generateSequence(directory) { it.parentFile }.firstOrNull { it.exists() } ?: directory
            StorageInfo(freeBytes = probe.usableSpace, totalBytes = probe.totalSpace)
        }

    /** The recording is written straight to its final place; the folder is created on demand. */
    override suspend fun newTemporaryFile(now: Date): File =
        withContext(io) {
            directory.mkdirs()
            File(directory, RecordingNames.unique(directory, RecordingNames.fileName(now)))
        }

    override suspend fun publish(
        temporary: File,
        metadata: RecordingMetadata,
    ): String =
        withContext(io) {
            val stored =
                if (temporary.parentFile?.canonicalFile == directory.canonicalFile) {
                    temporary
                } else {
                    moveIn(
                        temporary,
                    )
                }
            try {
                RecordingMetadata.fileFor(stored).writeText(metadata.serialize())
            } catch (_: IOException) {
                // The video is what matters; the gallery copes with missing metadata.
            }
            stored.name
        }

    private fun moveIn(temporary: File): File {
        directory.mkdirs()
        val target = File(directory, RecordingNames.unique(directory, temporary.name))
        if (!temporary.renameTo(target)) {
            temporary.copyTo(target)
            temporary.delete()
        }
        return target
    }

    companion object {
        /** `Android/data/<app>/files/Movies/Recordings`, or the internal storage when that is unavailable. */
        fun defaultDirectory(context: Context): File {
            val base =
                context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)
                    ?: File(context.filesDir, "movies")
            return File(base, "Recordings")
        }
    }
}
