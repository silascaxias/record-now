package com.silas.screenrecorder.data

import com.silas.screenrecorder.recording.AudioMode
import com.silas.screenrecorder.recording.VideoQuality
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.Calendar

@OptIn(ExperimentalCoroutinesApi::class)
class RecordingsRepositoryTest {
    @get:Rule val folder = TemporaryFolder()

    private val directory by lazy { File(folder.root, "Recordings") }
    private val repository by lazy { RecordingsRepository(directory, UnconfinedTestDispatcher()) }

    private fun video(name: String, modified: Long, content: String = "x"): File =
        File(directory, name).apply {
            directory.mkdirs()
            writeText(content)
            setLastModified(modified)
        }

    @Test
    fun `listing a folder that does not exist yet returns nothing`() = runTest {
        assertEquals(emptyList<Recording>(), repository.list())
    }

    @Test
    fun `the newest recording comes first`() = runTest {
        video("old.mp4", modified = 1_000_000)
        video("new.mp4", modified = 3_000_000)
        video("middle.mp4", modified = 2_000_000)

        assertEquals(listOf("new.mp4", "middle.mp4", "old.mp4"), repository.list().map { it.name })
    }

    @Test
    fun `only mp4 files are listed`() = runTest {
        video("clip.mp4", modified = 1_000_000)
        video("notes.txt", modified = 2_000_000)
        File(directory, "folder.mp4").mkdirs()

        assertEquals(listOf("clip.mp4"), repository.list().map { it.name })
    }

    @Test
    fun `a listed recording carries its size and modification time`() = runTest {
        video("clip.mp4", modified = 5_000_000, content = "abcd")

        val recording = repository.list().single()

        assertEquals(4L, recording.sizeBytes)
        assertEquals(5_000_000L, recording.lastModified)
    }

    @Test
    fun `deleting removes the file and reports success`() = runTest {
        val file = video("clip.mp4", modified = 1_000_000)

        val deleted = repository.delete(repository.list().single())

        assertTrue(deleted)
        assertFalse(file.exists())
    }

    @Test
    fun `deleting a file that is already gone reports failure`() = runTest {
        val recording = run {
            video("clip.mp4", modified = 1_000_000)
            repository.list().single()
        }
        recording.file.delete()

        assertFalse(repository.delete(recording))
    }

    @Test
    fun `a new output file is created inside a folder that is made on demand`() {
        val calendar = Calendar.getInstance().apply { set(2026, Calendar.OCTOBER, 14, 9, 5, 7) }

        val output = repository.newOutputFile(calendar.time)

        assertEquals(directory, output.parentFile)
        assertTrue(directory.isDirectory)
        assertEquals("Gravação_2026-10-14_09-05-07.mp4", output.name)
    }

    @Test
    fun `metadata written for a recording is listed with it`() = runTest {
        val file = video("clip.mp4", modified = 1_000_000)
        val metadata = RecordingMetadata(VideoQuality.P1080, AudioMode.DEVICE)

        repository.writeMetadata(file, metadata)

        assertEquals(metadata, repository.list().single().metadata)
    }

    @Test
    fun `a recording without metadata lists none`() = runTest {
        video("clip.mp4", modified = 1_000_000)

        assertNull(repository.list().single().metadata)
    }

    @Test
    fun `a damaged metadata file is ignored instead of failing the listing`() = runTest {
        val file = video("clip.mp4", modified = 1_000_000)
        RecordingMetadata.fileFor(file).writeText("quality=???")

        assertNull(repository.list().single().metadata)
    }

    @Test
    fun `the metadata file is not listed as a recording`() = runTest {
        val file = video("clip.mp4", modified = 1_000_000)
        repository.writeMetadata(file, RecordingMetadata(VideoQuality.P720, AudioMode.NONE))

        assertEquals(listOf("clip.mp4"), repository.list().map { it.name })
    }

    @Test
    fun `deleting a recording also deletes its metadata`() = runTest {
        val file = video("clip.mp4", modified = 1_000_000)
        repository.writeMetadata(file, RecordingMetadata(VideoQuality.P720, AudioMode.MIC))

        repository.delete(repository.list().single())

        assertFalse(RecordingMetadata.fileFor(file).exists())
    }
}
