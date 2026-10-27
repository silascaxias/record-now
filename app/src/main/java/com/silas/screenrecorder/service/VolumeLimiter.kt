package com.silas.screenrecorder.service

import android.content.Context
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings

/**
 * Keeps the media volume at [PERCENT] percent or lower while a recording with the microphone is under way, so the
 * speaker is not loud enough to drown the voice. The keys cannot be blocked: when the volume goes past the limit it
 * is put back, and when the recording ends the volume the user had comes back.
 */
internal class VolumeLimiter(private val context: Context) {
    private val manager = context.getSystemService(AudioManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private var observer: ContentObserver? = null
    private var originalVolume = NOT_STARTED
    private var limit = 0

    fun start() {
        if (observer != null || manager == null) return
        limit = capIndex(manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC), PERCENT)
        originalVolume = manager.getStreamVolume(AudioManager.STREAM_MUSIC)
        enforce(showUi = false)
        val watcher =
            object : ContentObserver(handler) {
                override fun onChange(selfChange: Boolean) = enforce(showUi = true)
            }
        observer = watcher
        context.contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, watcher)
    }

    fun stop() {
        val watcher = observer ?: return
        observer = null
        context.contentResolver.unregisterContentObserver(watcher)
        val current = manager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: return
        // The volume of before comes back unless the user chose a lower one while recording.
        if (originalVolume != NOT_STARTED && current >= minOf(originalVolume, limit)) {
            manager.setStreamVolume(AudioManager.STREAM_MUSIC, originalVolume, 0)
        }
        originalVolume = NOT_STARTED
    }

    private fun enforce(showUi: Boolean) {
        val audio = manager ?: return
        if (audio.getStreamVolume(AudioManager.STREAM_MUSIC) <= limit) return
        val flags = if (showUi) AudioManager.FLAG_SHOW_UI else 0
        runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, limit, flags) }
    }

    companion object {
        const val PERCENT = 40
        private const val NOT_STARTED = -1

        /** The highest volume index that stays within [percent] percent of [max]; never below the first step. */
        fun capIndex(
            max: Int,
            percent: Int,
        ): Int = (max * percent / 100).coerceAtLeast(1)
    }
}
