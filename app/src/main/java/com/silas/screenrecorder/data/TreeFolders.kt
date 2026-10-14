package com.silas.screenrecorder.data

import java.net.URLDecoder

/**
 * Reads the folder a user picked with the system's folder chooser. Works on the tree URI as
 * text, so it needs no Android classes.
 */
object TreeFolders {
    private const val LOCAL_STORAGE_PREFIX = "content://com.android.externalstorage.documents/tree/"
    private const val INTERNAL_VOLUME = "primary"

    /** A volume (the device storage or an SD card) and a folder path inside it. */
    data class Location(val volumeId: String, val path: String) {
        val isInternal: Boolean get() = volumeId == INTERNAL_VOLUME
    }

    /**
     * Only the device storage and SD cards can hold a recording: a cloud provider such as Google
     * Drive does not give the seekable file an MP4 needs while it is being written.
     */
    fun isLocalStorage(treeUri: String): Boolean = treeUri.startsWith(LOCAL_STORAGE_PREFIX)

    fun location(treeUri: String): Location? {
        val encodedId = treeUri.substringAfter("/tree/", missingDelimiterValue = "").substringBefore('/')
        if (encodedId.isEmpty()) return null
        val id = URLDecoder.decode(encodedId, "UTF-8")
        val separator = id.indexOf(':')
        if (separator <= 0) return null
        return Location(volumeId = id.substring(0, separator), path = id.substring(separator + 1))
    }
}
