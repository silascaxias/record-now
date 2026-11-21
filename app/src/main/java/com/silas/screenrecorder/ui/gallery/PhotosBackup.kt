package com.silas.screenrecorder.ui.gallery

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.silas.screenrecorder.R
import com.silas.screenrecorder.data.Recording
import com.silas.screenrecorder.data.RecordingProvider
import com.silas.screenrecorder.data.contentUri

internal const val GOOGLE_PHOTOS_PACKAGE = "com.google.android.apps.photos"

private const val PREFS = "photos_backup"
private const val KEY_HINT_SEEN = "account_hint_seen"

/**
 * Sends straight to the Google Photos app. Photos uploads to whichever account is active there, so the app never
 * knows or picks the account; that is why the first send explains it (see [photosHintSeen]).
 */
internal fun Context.sendToGooglePhotos(recordings: List<Recording>) {
    if (recordings.isEmpty()) return
    val intent =
        if (recordings.size == 1) {
            Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, recordings.single().contentUri())
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE)
                .putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(recordings.map { it.contentUri() }))
        }
    intent
        .setType(RecordingProvider.MIME_TYPE)
        .setPackage(GOOGLE_PHOTOS_PACKAGE)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, R.string.toast_photos_missing, Toast.LENGTH_LONG).show()
    }
}

/** Opens Google Photos itself, so the user can check or change the active account. */
internal fun Context.openGooglePhotos() {
    val launch = packageManager.getLaunchIntentForPackage(GOOGLE_PHOTOS_PACKAGE)
    if (launch == null) {
        Toast.makeText(this, R.string.toast_photos_missing, Toast.LENGTH_LONG).show()
        return
    }
    startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

internal fun Context.photosHintSeen(): Boolean =
    getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_HINT_SEEN, false)

internal fun Context.markPhotosHintSeen() {
    getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_HINT_SEEN, true).apply()
}
