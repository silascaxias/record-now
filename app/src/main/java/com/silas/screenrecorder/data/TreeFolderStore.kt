package com.silas.screenrecorder.data

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import androidx.core.net.toUri
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.Date

/**
 * Recordings kept in a folder the user chose with the system's folder chooser.
 *
 * The encoder still writes to a local file in [pendingDirectory]; [publish] copies it into the
 * chosen folder once it is finished. The qualities and audio modes live in [metadataDirectory],
 * inside the app, so nothing but the videos is added to the user's folder.
 */
class TreeFolderStore(
    context: Context,
    private val treeUri: Uri,
    private val pendingDirectory: File,
    private val metadataDirectory: File,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : RecordingStore {
    override val isDefault: Boolean = false

    private val resolver = context.contentResolver
    private val treeDocumentId = DocumentsContract.getTreeDocumentId(treeUri)
    private val folderUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocumentId)
    private val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocumentId)

    override suspend fun list(): List<Recording> =
        withContext(io) {
            val projection =
                arrayOf(
                    Document.COLUMN_DOCUMENT_ID,
                    Document.COLUMN_DISPLAY_NAME,
                    Document.COLUMN_SIZE,
                    Document.COLUMN_LAST_MODIFIED,
                    Document.COLUMN_MIME_TYPE,
                )
            val recordings =
                try {
                    resolver.query(childrenUri, projection, null, null, null)?.use(::readRecordings)
                } catch (error: RuntimeException) {
                    // A revoked grant, a deleted folder or a provider that is gone all end up here.
                    throw FolderUnavailableException(error)
                }
            recordings ?: throw FolderUnavailableException()
        }

    private fun readRecordings(cursor: Cursor): List<Recording> =
        buildList {
            while (cursor.moveToNext()) {
                val name = cursor.getString(1) ?: continue
                if (cursor.getString(4) == Document.MIME_TYPE_DIR || !RecordingPaths.isRecordingName(name)) continue
                val document = DocumentsContract.buildDocumentUriUsingTree(treeUri, cursor.getString(0))
                add(
                    Recording(
                        id = document.toString(),
                        name = name,
                        lastModified = cursor.getLong(3),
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
                    DocumentsContract.deleteDocument(resolver, recording.id.toUri())
                } catch (_: RuntimeException) {
                    false
                } catch (_: java.io.FileNotFoundException) {
                    false
                }
            if (deleted) metadataFile(recording.name).delete()
            deleted
        }

    /** Free space on an SD card or on a second volume cannot be known reliably, so it is not shown. */
    override suspend fun storage(): StorageInfo? = null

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
            val document =
                DocumentsContract.createDocument(resolver, folderUri, MIME_TYPE_MP4, temporary.name)
                    ?: throw IOException("Could not create ${temporary.name} in the chosen folder")
            try {
                resolver.openOutputStream(document, "wt")?.use { sink ->
                    temporary.inputStream().use { it.copyTo(sink) }
                } ?: throw IOException("Could not open ${temporary.name} for writing")
                // The local file is the only complete copy until this passes, so it is checked first.
                if (storedSize(document) != temporary.length()) {
                    throw IOException(
                        "The copy of ${temporary.name} is incomplete",
                    )
                }
            } catch (error: Exception) {
                runCatching { DocumentsContract.deleteDocument(resolver, document) }
                throw error
            }
            val storedName = storedName(document) ?: temporary.name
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

    private fun storedSize(document: Uri): Long = queryColumn(document, Document.COLUMN_SIZE) { it.getLong(0) } ?: -1L

    private fun storedName(document: Uri): String? =
        queryColumn(
            document,
            Document.COLUMN_DISPLAY_NAME,
        ) { it.getString(0) }

    private fun <T> queryColumn(
        document: Uri,
        column: String,
        read: (Cursor) -> T,
    ): T? =
        resolver.query(document, arrayOf(column), null, null, null)?.use { if (it.moveToFirst()) read(it) else null }

    companion object {
        private const val MIME_TYPE_MP4 = "video/mp4"

        /** True when new files can be created inside the folder behind [treeUri]. */
        fun canCreateIn(
            context: Context,
            treeUri: Uri,
        ): Boolean =
            try {
                val folder =
                    DocumentsContract.buildDocumentUriUsingTree(
                        treeUri,
                        DocumentsContract.getTreeDocumentId(treeUri),
                    )
                context.contentResolver.query(folder, arrayOf(Document.COLUMN_FLAGS), null, null, null)?.use {
                    it.moveToFirst() && it.getInt(0) and Document.FLAG_DIR_SUPPORTS_CREATE != 0
                } ?: false
            } catch (_: RuntimeException) {
                false
            }
    }
}
