package com.silas.screenrecorder.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TreeFoldersTest {
    private val internalTree = "content://com.android.externalstorage.documents/tree/primary%3AMovies%2FRecordNow"
    private val cardTree = "content://com.android.externalstorage.documents/tree/1A2B-3C4D%3AVideos"
    private val driveTree = "content://com.google.android.apps.docs.storage/tree/acc%3D1%3Bdoc%3Dencoded"

    @Test
    fun `folders of the device storage and of the SD card are accepted`() {
        assertTrue(TreeFolders.isLocalStorage(internalTree))
        assertTrue(TreeFolders.isLocalStorage(cardTree))
    }

    @Test
    fun `cloud folders and anything that is not a tree are refused`() {
        assertFalse(TreeFolders.isLocalStorage(driveTree))
        assertFalse(
            TreeFolders.isLocalStorage("content://com.android.externalstorage.documents/document/primary%3AMovies"),
        )
        assertFalse(TreeFolders.isLocalStorage("file:///sdcard/Movies"))
        assertFalse(TreeFolders.isLocalStorage(""))
    }

    @Test
    fun `a folder inside the internal storage is described by its path`() {
        assertEquals(
            TreeFolders.Location(volumeId = "primary", path = "Movies/RecordNow"),
            TreeFolders.location(internalTree),
        )
        assertTrue(TreeFolders.location(internalTree)!!.isInternal)
    }

    @Test
    fun `a folder on an SD card keeps the card id`() {
        val location = TreeFolders.location(cardTree)!!

        assertEquals("1A2B-3C4D", location.volumeId)
        assertEquals("Videos", location.path)
        assertFalse(location.isInternal)
    }

    @Test
    fun `the root of a volume has an empty path`() {
        val root = "content://com.android.externalstorage.documents/tree/primary%3A"

        assertEquals(TreeFolders.Location("primary", ""), TreeFolders.location(root))
    }

    @Test
    fun `encoded characters in the path are decoded`() {
        val tree = "content://com.android.externalstorage.documents/tree/primary%3AMovies%2FMeus%20V%C3%ADdeos"

        assertEquals("Movies/Meus Vídeos", TreeFolders.location(tree)!!.path)
    }

    @Test
    fun `text that is not a tree has no location`() {
        assertNull(TreeFolders.location(""))
        assertNull(TreeFolders.location("content://com.android.externalstorage.documents/tree/"))
        assertNull(TreeFolders.location("content://com.android.externalstorage.documents/tree/nocolon"))
    }
}
