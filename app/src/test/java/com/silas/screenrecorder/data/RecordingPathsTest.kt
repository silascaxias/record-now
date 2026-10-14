package com.silas.screenrecorder.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class RecordingPathsTest {
    @get:Rule val folder = TemporaryFolder()

    private fun root(): File = folder.newFolder("Recordings")

    @Test
    fun `an mp4 inside the root resolves to its canonical file`() {
        val root = root()
        File(root, "gravacao_1.mp4").writeText("x")

        val resolved = RecordingPaths.resolve(root, "gravacao_1.mp4")

        assertEquals(File(root.canonicalFile, "gravacao_1.mp4"), resolved)
    }

    @Test
    fun `a missing name is rejected`() {
        assertNull(RecordingPaths.resolve(root(), null))
    }

    @Test
    fun `parent traversal is rejected`() {
        val root = root()
        File(folder.root, "secret.mp4").writeText("x")

        assertNull(RecordingPaths.resolve(root, "../secret.mp4"))
    }

    @Test
    fun `files in a subfolder are rejected`() {
        val root = root()
        File(root, "sub").mkdirs()
        File(root, "sub/video.mp4").writeText("x")

        assertNull(RecordingPaths.resolve(root, "sub/video.mp4"))
    }

    @Test
    fun `files that are not mp4 are rejected`() {
        val root = root()
        File(root, "notes.txt").writeText("x")

        assertNull(RecordingPaths.resolve(root, "notes.txt"))
    }
}
