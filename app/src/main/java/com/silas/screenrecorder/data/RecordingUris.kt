package com.silas.screenrecorder.data

import android.net.Uri
import androidx.core.net.toUri
import java.io.File

private const val CONTENT_PREFIX = "content://"

/** True when the recording lives in a folder the user chose, so its id is already a content URI. */
fun Recording.isDocument(): Boolean = id.startsWith(CONTENT_PREFIX)

/** The address other apps (and the preview loader) use to open this recording. */
fun Recording.contentUri(): Uri = if (isDocument()) id.toUri() else RecordingProvider.uriFor(File(id))
