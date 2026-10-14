package com.silas.screenrecorder.ui.gallery

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.silas.screenrecorder.R
import com.silas.screenrecorder.data.Recording
import com.silas.screenrecorder.data.RecordingProvider

internal fun Context.playRecording(recording: Recording) {
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(RecordingProvider.uriFor(recording.file), RecordingProvider.MIME_TYPE)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, R.string.toast_no_player, Toast.LENGTH_LONG).show()
    }
}

internal fun Context.shareRecording(recording: Recording) {
    val intent = Intent(Intent.ACTION_SEND)
        .setType(RecordingProvider.MIME_TYPE)
        .putExtra(Intent.EXTRA_STREAM, RecordingProvider.uriFor(recording.file))
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    startActivity(Intent.createChooser(intent, getString(R.string.gallery_share_chooser)))
}
