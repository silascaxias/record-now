package com.silas.screenrecorder.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import com.silas.screenrecorder.MainActivity
import com.silas.screenrecorder.R

/** Builds the ongoing notification with its pause/resume and stop controls. */
internal class RecordingNotifications(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel =
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply { description = context.getString(R.string.notification_channel_description) }
        manager.createNotificationChannel(channel)
    }

    fun update(paused: Boolean) = manager.notify(NOTIFICATION_ID, build(paused))

    fun updateCountdown(remaining: Int) = manager.notify(NOTIFICATION_ID, buildCountdown(remaining))

    /** Shown while a finished recording is copied to its folder; there is nothing to press. */
    @Suppress("DEPRECATION")
    fun updateSaving() {
        val builder =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Notification.Builder(context, CHANNEL_ID)
            } else {
                Notification.Builder(context)
            }
        manager.notify(
            NOTIFICATION_ID,
            builder
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(R.string.notification_title_saving))
                .setContentText(context.getString(R.string.notification_text_saving))
                .setOngoing(true)
                .setCategory(Notification.CATEGORY_SERVICE)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .build(),
        )
    }

    /** Shown while the countdown runs; its only action cancels the start. */
    @Suppress("DEPRECATION")
    fun buildCountdown(remaining: Int): Notification {
        val cancel =
            PendingIntent.getService(
                context,
                REQUEST_STOP,
                ScreenRecordService.command(context, ScreenRecordService.ACTION_STOP),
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
            .setContentTitle(context.getString(R.string.notification_title_countdown, remaining))
            .setContentText(context.getString(R.string.notification_text_countdown))
            .setOngoing(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(
                Notification.Action.Builder(null as Icon?, context.getString(R.string.action_cancel), cancel).build(),
            )
            .build()
    }

    @Suppress("DEPRECATION")
    fun build(paused: Boolean): Notification {
        val open =
            PendingIntent.getActivity(
                context,
                REQUEST_OPEN,
                Intent(context, MainActivity::class.java),
                PENDING_FLAGS,
            )
        val toggleAction = if (paused) ScreenRecordService.ACTION_RESUME else ScreenRecordService.ACTION_PAUSE
        val toggleLabel = context.getString(if (paused) R.string.action_resume else R.string.action_pause)
        val toggle =
            PendingIntent.getService(
                context,
                REQUEST_TOGGLE,
                ScreenRecordService.command(context, toggleAction),
                PENDING_FLAGS,
            )
        val stop =
            PendingIntent.getService(
                context,
                REQUEST_STOP,
                ScreenRecordService.command(context, ScreenRecordService.ACTION_STOP),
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
            .setContentTitle(
                context.getString(
                    if (paused) R.string.notification_title_paused else R.string.notification_title_recording,
                ),
            )
            .setContentText(context.getString(R.string.notification_text))
            .setOngoing(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(null as Icon?, toggleLabel, toggle).build())
            .addAction(
                Notification.Action.Builder(null as Icon?, context.getString(R.string.action_stop), stop).build(),
            )
            .build()
    }

    companion object {
        const val NOTIFICATION_ID = 41
        private const val CHANNEL_ID = "recording"
        private const val REQUEST_OPEN = 1
        private const val REQUEST_TOGGLE = 2
        private const val REQUEST_STOP = 3
        private const val PENDING_FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    }
}
