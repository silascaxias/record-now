package com.silas.screenrecorder.ui.gallery

import com.silas.screenrecorder.data.Recording
import java.text.Normalizer
import java.util.Locale

enum class RecordingSort { Newest, Oldest, Largest, Smallest }

internal fun List<Recording>.sortedWith(sort: RecordingSort): List<Recording> =
    when (sort) {
        RecordingSort.Newest -> sortedByDescending { it.lastModified }
        RecordingSort.Oldest -> sortedBy { it.lastModified }
        RecordingSort.Largest -> sortedByDescending { it.sizeBytes }
        RecordingSort.Smallest -> sortedBy { it.sizeBytes }
    }

/** Keeps recordings whose name contains [query], ignoring case and accents. */
internal fun List<Recording>.search(query: String): List<Recording> {
    val needle = query.trim().withoutAccents()
    if (needle.isEmpty()) return this
    return filter { it.name.withoutAccents().contains(needle, ignoreCase = true) }
}

/** "02:14", or "1:02:03" once it reaches an hour. */
fun formatDuration(millis: Long): String {
    val totalSeconds = millis / 1_000
    val hours = totalSeconds / 3_600
    val minutes = totalSeconds % 3_600 / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
    }
}

private val DIACRITICS = Regex("\\p{Mn}+")

private fun String.withoutAccents(): String = DIACRITICS.replace(Normalizer.normalize(this, Normalizer.Form.NFD), "")
