package com.silas.screenrecorder.testutil

import com.silas.screenrecorder.data.Recording
import com.silas.screenrecorder.data.RecordingMetadata
import com.silas.screenrecorder.data.RecordingStore
import com.silas.screenrecorder.data.StorageInfo
import java.io.File
import java.util.Date

/** A store of the public kind, whose recordings have content URIs as ids, kept in memory. */
class FakeDocumentStore(vararg initial: Recording) : RecordingStore {
    val recordings = initial.toMutableList()
    val published = mutableListOf<String>()

    override val isDefault = false

    override fun owns(recording: Recording) = recording.id.startsWith("content://")

    override suspend fun list(): List<Recording> = recordings.toList()

    override suspend fun metadata(recording: Recording): RecordingMetadata? = null

    override suspend fun delete(recording: Recording) = recordings.remove(recording)

    override suspend fun storage(): StorageInfo? = null

    override suspend fun newTemporaryFile(now: Date): File = File("unused")

    override suspend fun publish(
        temporary: File,
        metadata: RecordingMetadata,
    ): String {
        published += temporary.name
        return temporary.name
    }

    companion object {
        fun recording(
            name: String,
            modified: Long,
        ) = Recording(
            id = "content://media/external/video/media/$name",
            name = name,
            lastModified = modified,
            sizeBytes = 1,
        )
    }
}
