package com.silas.screenrecorder.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.core.net.toUri
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.Date

/**
 * Recordings kept in the public Movies/RecordNow folder, through MediaStore. Unlike the folder of the app, this
 * one is not erased when the app is uninstalled, and the videos show up in the gallery of the device.
 *
 * The encoder writes to a local file in [pendingDirectory]; [publish] copies it into the folder once it is
 * finished. The qualities and audio modes live in [metadataDirectory], inside the app.
 */
@RequiresApi(Build.VERSION_CODES.Q)
class MediaStoreRecordingStore(
    context: Context,
    private val pendingDirectory: File,
    private val metadataDirectory: File,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : RecordingStore {
    override val isDefault: Boolean = false

    private val resolver = context.contentResolver
    private val collection: Uri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI

    override fun owns(recording: Recording): Boolean = recording.isDocument()

    override suspend fun list(): List<Recording> =
        withContext(io) {
            val projection =
                arrayOf(
                    MediaStore.Video.Media._ID,
                    MediaStore.Video.Media.DISPLAY_NAME,
                    MediaStore.Video.Media.SIZE,
                    MediaStore.Video.Media.DATE_MODIFIED,
                )
            val selection = "${MediaStore.Video.Media.RELATIVE_PATH}=? AND ${MediaStore.Video.Media.MIME_TYPE}=?"
            val arguments = arrayOf("$RELATIVE_FOLDER/", MIME_TYPE_MP4)
            val recordings =
                try {
                    resolver.query(collection, projection, selection, arguments, null)?.use(::readRecordings)
                } catch (error: RuntimeException) {
                    throw FolderUnavailableException(error)
                }
            recordings ?: throw FolderUnavailableException()
        }

    private fun readRecordings(cursor: Cursor): List<Recording> =
        buildList {
            while (cursor.moveToNext()) {
                val name = cursor.getString(1) ?: continue
                if (!RecordingPaths.isRecordingName(name)) continue
                add(
                    Recording(
                        id = ContentUris.withAppendedId(collection, cursor.getLong(0)).toString(),
                        name = name,
                        lastModified = cursor.getLong(3) * MILLIS_PER_SECOND,
                        sizeBytes = cursor.getLong(2),
                    ),
                )
            }
        }

    override suspend fun metadata(recording: Recording): RecordingMetadata? =
        withContext(io) {
            try {
                RecordingMetadata.parse(metadataFile(recording.name).readText())
            } catch (_: IOException) {
                null
            }
        }

    override suspend fun delete(recording: Recording): Boolean =
        withContext(io) {
            val deleted =
                try {
                    resolver.delete(recording.id.toUri(), null, null) > 0
                } catch (_: SecurityException) {
                    false
                }
            if (deleted) metadataFile(recording.name).delete()
            deleted
        }

    @Suppress("DEPRECATION")
    override suspend fun storage(): StorageInfo =
        withContext(io) {
            val stats = StatFs(Environment.getExternalStorageDirectory().path)
            StorageInfo(freeBytes = stats.availableBytes, totalBytes = stats.totalBytes)
        }

    override suspend fun newTemporaryFile(now: Date): File =
        withContext(io) {
            pendingDirectory.mkdirs()
            File(pendingDirectory, RecordingNames.unique(pendingDirectory, RecordingNames.fileName(now)))
        }

    override suspend fun publish(
        temporary: File,
        metadata: RecordingMetadata,
    ): String =
        withContext(io) {
            val values =
                ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, temporary.name)
                    put(MediaStore.Video.Media.MIME_TYPE, MIME_TYPE_MP4)
                    put(MediaStore.Video.Media.RELATIVE_PATH, RELATIVE_FOLDER)
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            val item =
                resolver.insert(collection, values)
                    ?: throw IOException("Could not create ${temporary.name} in $RELATIVE_FOLDER")
            try {
                val copied =
                    resolver.openOutputStream(item, "w")?.use { sink ->
                        temporary.inputStream().use { it.copyTo(sink) }
                    } ?: throw IOException("Could not open ${temporary.name} for writing")
                // The local file is the only complete copy until this passes, so it is checked first.
                if (copied != temporary.length()) throw IOException("The copy of ${temporary.name} is incomplete")
                val ready = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
                resolver.update(item, ready, null, null)
            } catch (error: Exception) {
                runCatching { resolver.delete(item, null, null) }
                throw error
            }
            val storedName = storedName(item) ?: temporary.name
            try {
                metadataDirectory.mkdirs()
                metadataFile(storedName).writeText(metadata.serialize())
            } catch (_: IOException) {
                // The video is what matters; the gallery copes with missing metadata.
            }
            temporary.delete()
            storedName
        }

    private fun metadataFile(name: String) = File(metadataDirectory, "$name.meta")

    private fun storedName(item: Uri): String? =
        resolver.query(item, arrayOf(MediaStore.Video.Media.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }

    companion object {
        /** Where the videos go, under the public Movies folder; also the value MediaStore keeps as their path. */
        private const val RELATIVE_FOLDER = "Movies/RecordNow"
        private const val MIME_TYPE_MP4 = "video/mp4"
        private const val MILLIS_PER_SECOND = 1_000L
    }
}
