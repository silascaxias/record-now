package com.silas.screenrecorder.data

import com.silas.screenrecorder.recording.AudioMode
import com.silas.screenrecorder.recording.VideoQuality
import com.silas.screenrecorder.testutil.FailingRecordingStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.util.Date

@OptIn(ExperimentalCoroutinesApi::class)
class RecordingsRepositoryTest {
    @get:Rule val folder = TemporaryFolder()

    private val metadata = RecordingMetadata(VideoQuality.P720, AudioMode.NONE)
    private val defaultDirectory by lazy { File(folder.root, "default") }
    private val defaultStore by lazy { AppFolderStore(defaultDirectory, UnconfinedTestDispatcher()) }

    private fun repository(current: RecordingStore = defaultStore) =
        RecordingsRepository(currentStore = { current }, fallbackStore = defaultStore)

    private fun video(
        name: String,
        modified: Long,
        content: String = "x",
    ) = File(defaultDirectory, name).apply {
        defaultDirectory.mkdirs()
        writeText(content)
        setLastModified(modified)
    }

    @Test
    fun `recordings are listed newest first with their metadata`() =
        runTest {
            video("old.mp4", modified = 1_000_000)
            val newer = video("new.mp4", modified = 3_000_000)
            defaultStore.publish(newer, metadata)

            val recordings = repository().list()

            assertEquals(listOf("new.mp4", "old.mp4"), recordings.map { it.name })
            assertEquals(metadata, recordings.first().metadata)
            assertEquals(null, recordings.last().metadata)
        }

    @Test
    fun `an unreadable folder is reported, not hidden as an empty list`() =
        runTest {
            val result = runCatching { repository(FailingRecordingStore()).list() }

            assertTrue(result.exceptionOrNull() is FolderUnavailableException)
        }

    @Test
    fun `deleting a recording removes it`() =
        runTest {
            video("clip.mp4", modified = 1_000_000)
            val repository = repository()

            assertTrue(repository.delete(repository.list().single()))

            assertEquals(emptyList<Recording>(), repository.list())
        }

    @Test
    fun `a finished recording is stored in the chosen folder`() =
        runTest {
            val temporary = defaultStore.newTemporaryFile(Date()).apply { writeText("video") }

            val outcome = repository().publish(temporary, metadata)

            assertEquals(PublishOutcome.Saved(temporary.name), outcome)
        }

    @Test
    fun `when the chosen folder fails the recording is kept in the default folder`() =
        runTest {
            val pending = folder.newFolder("pending")
            val temporary = File(pending, "Gravação_x.mp4").apply { writeText("video") }

            val outcome = repository(FailingRecordingStore()).publish(temporary, metadata)

            assertEquals(PublishOutcome.SavedInDefaultFolder("Gravação_x.mp4"), outcome)
            assertEquals("video", File(defaultDirectory, "Gravação_x.mp4").readText())
            assertFalse(temporary.exists())
        }

    @Test
    fun `when even the default folder fails the file is not lost`() =
        runTest {
            val temporary = folder.newFile("Gravação_y.mp4").apply { writeText("video") }
            val failingDefault = FailingRecordingStore(isDefault = true)
            val repository = RecordingsRepository(currentStore = { failingDefault }, fallbackStore = failingDefault)

            val outcome = repository.publish(temporary, metadata)

            assertEquals(PublishOutcome.NotSaved, outcome)
            assertTrue(temporary.exists())
        }

    @Test
    fun `the default folder is not tried twice`() =
        runTest {
            val temporary = folder.newFile("Gravação_z.mp4").apply { writeText("video") }
            var attempts = 0
            val counting =
                object : RecordingStore by FailingRecordingStore(isDefault = true) {
                    override suspend fun publish(
                        temporary: File,
                        metadata: RecordingMetadata,
                    ): String {
                        attempts++
                        throw IOException("no space")
                    }
                }

            RecordingsRepository(currentStore = { counting }, fallbackStore = counting).publish(temporary, metadata)

            assertEquals(1, attempts)
        }
}
