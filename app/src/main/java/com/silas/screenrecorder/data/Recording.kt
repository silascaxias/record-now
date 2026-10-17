package com.silas.screenrecorder.data

data class Recording(
    /** Where the video is: a file path in the app folder, or the content URI (as text) of a video in the public folder. */
    val id: String,
    val name: String,
    val lastModified: Long,
    val sizeBytes: Long,
    /** Null for videos recorded before metadata existed. */
    val metadata: RecordingMetadata? = null,
)
