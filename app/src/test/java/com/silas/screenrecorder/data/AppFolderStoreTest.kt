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
class AppFolderStoreTest {
    @get:Rule val folder = TemporaryFolder()

    private val directory by lazy { File(folder.root, "Recordings") }
    private val store by lazy { AppFolderStore(directory, UnconfinedTestDispatcher()) }
    private val metadata = RecordingMetadata(VideoQuality.P1080, AudioMode.MIC)

    private fun video(
        name: String,
        modified: Long,
        content: String = "x",
    ): File =
        File(directory, name).apply {
            directory.mkdirs()
            writeText(content)
            setLastModified(modified)
        }

    @Test
    fun `a folder that does not exist yet lists nothing`() =
        runTest {
            assertEquals(emptyList<Recording>(), store.list())
        }

    @Test
    fun `only mp4 files are listed, with their size and date`() =
        runTest {
            video("clip.mp4", modified = 5_000_000, content = "abcd")
            video("notes.txt", modified = 2_000_000)
            File(directory, "folder.mp4").mkdirs()

            val recording = store.list().single()

            assertEquals("clip.mp4", recording.name)
            assertEquals(4L, recording.sizeBytes)
            assertEquals(5_000_000L, recording.lastModified)
        }

    @Test
    fun `the id of a listed recording is where its file is`() =
        runTest {
            val file = video("clip.mp4", modified = 1_000_000)

            assertEquals(file.path, store.list().single().id)
        }

    @Test
    fun `new temporary files are named from the time and the folder is made on demand`() =
        runTest {
            val calendar = Calendar.getInstance().apply { set(2026, Calendar.OCTOBER, 14, 9, 5, 7) }

            val file = store.newTemporaryFile(calendar.time)

            assertEquals(directory, file.parentFile)
            assertTrue(directory.isDirectory)
            assertEquals("Gravação_2026-10-14_09-05-07.mp4", file.name)
        }

    @Test
    fun `publishing a file already in the folder stores its metadata and keeps the name`() =
        runTest {
            val file = store.newTemporaryFile(java.util.Date())
            file.writeText("video")

            val name = store.publish(file, metadata)

            assertEquals(file.name, name)
            val listed = store.list().single()
            assertEquals(metadata, store.metadata(listed))
        }

    @Test
    fun `publishing a file from elsewhere moves it into the folder`() =
        runTest {
            val pending = folder.newFolder("pending")
            val temporary = File(pending, "Gravação_a.mp4").apply { writeText("video") }

            val name = store.publish(temporary, metadata)

            assertEquals("Gravação_a.mp4", name)
            assertFalse(temporary.exists())
            assertEquals("video", File(directory, name).readText())
        }

    @Test
    fun `a file that would overwrite another gets a different name`() =
        runTest {
            video("Gravação_a.mp4", modified = 1_000_000, content = "first")
            val pending = folder.newFolder("pending")
            val temporary = File(pending, "Gravação_a.mp4").apply { writeText("second") }

            val name = store.publish(temporary, metadata)

            assertEquals("Gravação_a_1.mp4", name)
            assertEquals("first", File(directory, "Gravação_a.mp4").readText())
            assertEquals("second", File(directory, name).readText())
        }

    @Test
    fun `a recording without metadata has none`() =
        runTest {
            video("clip.mp4", modified = 1_000_000)

            assertNull(store.metadata(store.list().single()))
        }

    @Test
    fun `a damaged metadata file is ignored`() =
        runTest {
            val file = video("clip.mp4", modified = 1_000_000)
            RecordingMetadata.fileFor(file).writeText("quality=???")

            assertNull(store.metadata(store.list().single()))
        }

    @Test
    fun `the metadata file is not listed as a recording`() =
        runTest {
            val file = video("clip.mp4", modified = 1_000_000)
            store.publish(file, metadata)

            assertEquals(listOf("clip.mp4"), store.list().map { it.name })
        }

    @Test
    fun `deleting removes the video and its metadata`() =
        runTest {
            val file = video("clip.mp4", modified = 1_000_000)
            store.publish(file, metadata)

            val deleted = store.delete(store.list().single())

            assertTrue(deleted)
            assertFalse(file.exists())
            assertFalse(RecordingMetadata.fileFor(file).exists())
        }

    @Test
    fun `deleting a file that is already gone reports failure`() =
        runTest {
            val file = video("clip.mp4", modified = 1_000_000)
            val recording = store.list().single()
            file.delete()

            assertFalse(store.delete(recording))
        }

    @Test
    fun `the storage of the volume is reported`() =
        runTest {
            val storage = store.storage()

            assertTrue(storage.totalBytes > 0)
        }

    @Test
    fun `it keeps recordings that are files and not those of the public folder`() {
        val file = Recording(id = File(directory, "a.mp4").path, name = "a.mp4", lastModified = 0, sizeBytes = 1)
        val public = file.copy(id = "content://media/external/video/media/1")

        assertTrue(store.owns(file))
        assertFalse(store.owns(public))
    }

    @Test
    fun `this store is the default folder`() {
        assertTrue(store.isDefault)
    }
}
