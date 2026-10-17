package com.silas.screenrecorder.testutil

import com.silas.screenrecorder.data.FolderUnavailableException
import com.silas.screenrecorder.data.Recording
import com.silas.screenrecorder.data.RecordingMetadata
import com.silas.screenrecorder.data.RecordingStore
import com.silas.screenrecorder.data.StorageInfo
import java.io.File
import java.io.IOException
import java.util.Date

/** A folder that cannot be read or written, like a chosen folder whose access was revoked. */
class FailingRecordingStore(override val isDefault: Boolean = false) : RecordingStore {
    override fun owns(recording: Recording) = false

    override suspend fun list(): List<Recording> = throw FolderUnavailableException()

    override suspend fun metadata(recording: Recording): RecordingMetadata? = null

    override suspend fun delete(recording: Recording) = false

    override suspend fun storage(): StorageInfo? = null

    override suspend fun newTemporaryFile(now: Date): File = File("unused")

    override suspend fun publish(
        temporary: File,
        metadata: RecordingMetadata,
    ): String = throw IOException("no space")
}
