package com.silas.screenrecorder.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import com.silas.screenrecorder.R

/** The ongoing notification that keeps the bubble alive and offers a way to close it. */
internal class BubbleNotification(private val context: Context) {
    fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel =
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.bubble_channel_name),
                NotificationManager.IMPORTANCE_MIN,
            ).apply { description = context.getString(R.string.bubble_channel_description) }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    @Suppress("DEPRECATION")
    fun build(): Notification {
        val close =
            PendingIntent.getService(
                context,
                REQUEST_CLOSE,
                BubbleService.command(context, BubbleService.ACTION_CLOSE),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        val builder =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Notification.Builder(context, CHANNEL_ID)
            } else {
                Notification.Builder(context)
            }
        return builder
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.bubble_notification_title))
            .setContentText(context.getString(R.string.bubble_notification_text))
            .setOngoing(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            .addAction(
                Notification.Action.Builder(null as Icon?, context.getString(R.string.action_close), close).build(),
            )
            .build()
    }

    companion object {
        const val NOTIFICATION_ID = 42
        private const val CHANNEL_ID = "bubble"
        private const val REQUEST_CLOSE = 4
    }
}
