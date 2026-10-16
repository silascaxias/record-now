package com.silas.screenrecorder.data

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object RecordingNames {
    private const val PREFIX = "Gravação_"
    private const val STAMP_PATTERN = "yyyy-MM-dd_HH-mm-ss"

    fun fileName(now: Date): String =
        "$PREFIX${SimpleDateFormat(STAMP_PATTERN, Locale.US).format(now)}${RecordingPaths.EXTENSION}"

    /** [name], or [name] with a number before the extension when [directory] already has it. */
    fun unique(
        directory: File,
        name: String,
    ): String {
        if (!File(directory, name).exists()) return name
        val base = name.removeSuffix(RecordingPaths.EXTENSION)
        var number = 1
        while (File(directory, "${base}_$number${RecordingPaths.EXTENSION}").exists()) number++
        return "${base}_$number${RecordingPaths.EXTENSION}"
    }
}
