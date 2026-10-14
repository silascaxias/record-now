package com.silas.screenrecorder.data

import java.io.File

data class Recording(
    val file: File,
    val name: String,
    val lastModified: Long,
    val sizeBytes: Long,
)
