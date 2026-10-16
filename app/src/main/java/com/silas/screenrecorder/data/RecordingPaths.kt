package com.silas.screenrecorder.data

import java.io.File
import java.io.IOException

object RecordingPaths {
    const val EXTENSION = ".mp4"

    fun isRecordingName(name: String): Boolean = name.endsWith(EXTENSION)

    /** Returns the canonical file only if it is an mp4 placed directly inside [root]. */
    fun resolve(
        root: File,
        name: String?,
    ): File? {
        if (name == null) return null
        return try {
            val canonicalRoot = root.canonicalFile
            val canonical = File(root, name).canonicalFile
            canonical.takeIf { it.parentFile == canonicalRoot && isRecordingName(it.name) }
        } catch (_: IOException) {
            null
        }
    }
}
