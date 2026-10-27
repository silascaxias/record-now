package com.silas.screenrecorder.ui.gallery

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.silas.screenrecorder.R
import com.silas.screenrecorder.data.Recording
import com.silas.screenrecorder.data.RecordingProvider
import com.silas.screenrecorder.data.contentUri

/** The intent that opens the video in a player of the user's choice. */
internal fun playIntent(recording: Recording): Intent =
    Intent(Intent.ACTION_VIEW)
        .setDataAndType(recording.contentUri(), RecordingProvider.MIME_TYPE)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

internal fun Context.playRecording(recording: Recording) {
    val intent = playIntent(recording)
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, R.string.toast_no_player, Toast.LENGTH_LONG).show()
    }
}

internal fun Context.shareRecording(recording: Recording) {
    val intent =
        Intent(Intent.ACTION_SEND)
            .setType(RecordingProvider.MIME_TYPE)
            .putExtra(Intent.EXTRA_STREAM, recording.contentUri())
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    startActivity(Intent.createChooser(intent, getString(R.string.gallery_share_chooser)))
}

/** One recording goes as a single stream; several go together in one message. */
internal fun Context.shareRecordings(recordings: List<Recording>) {
    if (recordings.size == 1) {
        shareRecording(recordings.single())
        return
    }
    val uris = ArrayList(recordings.map { it.contentUri() })
    val intent =
        Intent(Intent.ACTION_SEND_MULTIPLE)
            .setType(RecordingProvider.MIME_TYPE)
            .putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    startActivity(Intent.createChooser(intent, getString(R.string.gallery_share_chooser)))
}
