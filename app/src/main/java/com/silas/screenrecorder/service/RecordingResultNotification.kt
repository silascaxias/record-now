package com.silas.screenrecorder.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import com.silas.screenrecorder.R
import com.silas.screenrecorder.ui.gallery.GalleryActivity

/**
 * Tells the user that a recording was stored, with a Delete action when the notification is expanded. Unlike the
 * ongoing notification of the recording, this one stays until it is dismissed, and every recording has its own.
 */
internal class RecordingResultNotification(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    /** Returns false, without posting, when the user turned notifications off: the caller tells them another way. */
    fun post(
        name: String,
        message: String,
    ): Boolean {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        ensureChannel()
        manager.notify(idFor(name), build(name, message))
        return true
    }

    @Suppress("DEPRECATION")
    fun build(
        name: String,
        message: String,
    ): Notification {
        val id = idFor(name)
        val open =
            PendingIntent.getActivity(
                context,
                id,
                Intent(context, GalleryActivity::class.java),
                PENDING_FLAGS,
            )
        val delete =
            PendingIntent.getBroadcast(
                context,
                id,
                RecordingResultReceiver.deleteIntent(context, name, id),
                PENDING_FLAGS,
            )
        val builder =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Notification.Builder(context, CHANNEL_ID)
            } else {
                Notification.Builder(context)
            }
        return builder
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notification_result_title))
            .setContentText(message)
            .setStyle(Notification.BigTextStyle().bigText(message))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_STATUS)
            .addAction(
                Notification.Action.Builder(null as Icon?, context.getString(R.string.action_delete), delete).build(),
            )
            .build()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel =
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_result_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notification_result_channel_description)
                setSound(null, null)
                enableVibration(false)
            }
        manager.createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL_ID = "result"
        private const val ID_BASE = 1_000
        private const val ID_MASK = 0xFFFFF
        private const val PENDING_FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

        /** One id per recording, so two in a row do not replace each other. */
        fun idFor(name: String): Int = ID_BASE + (name.hashCode() and ID_MASK)
    }
}
