package com.silas.screenrecorder.data

import java.io.File
import java.util.Date

data class StorageInfo(val freeBytes: Long, val totalBytes: Long)

/** The place cannot be read: it is gone, or the access to it was revoked. */
class FolderUnavailableException(cause: Throwable? = null) : Exception(cause)

/** A place that holds finished recordings. */
interface RecordingStore {
    /** True for the app's own folder, which is also where a recording goes when another one fails. */
    val isDefault: Boolean

    /** Whether [recording] is kept by this store, going by the kind of id it has. */
    fun owns(recording: Recording): Boolean

    /** @throws FolderUnavailableException when the folder cannot be read. */
    suspend fun list(): List<Recording>

    suspend fun metadata(recording: Recording): RecordingMetadata?

    suspend fun delete(recording: Recording): Boolean

    /** Free and total space, or null when it cannot be known reliably. */
    suspend fun storage(): StorageInfo?

    /** A local file for the encoder to write to; [publish] turns it into a stored recording. */
    suspend fun newTemporaryFile(now: Date): File

    /** Moves the finished [temporary] file into the store and returns the name it was stored under. */
    suspend fun publish(
        temporary: File,
        metadata: RecordingMetadata,
    ): String
}
