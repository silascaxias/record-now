package com.silas.screenrecorder.data

import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.silas.screenrecorder.recording.AudioMode
import com.silas.screenrecorder.recording.VideoQuality
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Date

/** Runs against the real MediaStore: a recording must land in the public folder and be listable and deletable. */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = Build.VERSION_CODES.Q)
class MediaStoreRecordingStoreTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val root = File(context.cacheDir, "media-store-test")
    private lateinit var store: MediaStoreRecordingStore
    private val published = mutableListOf<String>()

    @Before
    fun setUp() {
        root.deleteRecursively()
        store = MediaStoreRecordingStore(context, File(root, "pending"), File(root, "meta"))
    }

    @After
    fun tearDown() =
        runBlocking {
            val all = store.list()
            for (name in published) all.firstOrNull { it.name == name }?.let { store.delete(it) }
            root.deleteRecursively()
            Unit
        }

    @Test
    fun a_published_recording_is_listed_with_its_metadata_and_the_local_file_is_gone() =
        runBlocking {
            val temporary = store.newTemporaryFile(Date()).apply { writeBytes(ByteArray(4_096) { it.toByte() }) }
            val metadata = RecordingMetadata(VideoQuality.P1080, AudioMode.MIC)

            val name = store.publish(temporary, metadata).also { published += it }

            val listed = store.list().firstOrNull { it.name == name }
            assertNotNull(listed)
            assertEquals(4_096L, listed!!.sizeBytes)
            assertEquals(metadata, store.metadata(listed))
            assertFalse(temporary.exists())
        }

    @Test
    fun deleting_a_published_recording_removes_it_from_the_list() =
        runBlocking {
            val temporary = store.newTemporaryFile(Date()).apply { writeBytes(ByteArray(1_024)) }
            val name = store.publish(temporary, RecordingMetadata(VideoQuality.P720, AudioMode.NONE))
            val listed = store.list().first { it.name == name }

            val deleted = store.delete(listed)

            assertTrue(deleted)
            assertFalse(store.list().any { it.name == name })
        }
}
