package com.silas.screenrecorder.service

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import com.silas.screenrecorder.recording.OutputRoute

/**
 * Watches the audio outputs while the microphone is being recorded: once the sound of other apps goes to the
 * speaker again (the headphones were taken off) the microphone would hear it, so [onSpeaker] is called.
 */
class HeadphoneGuard(
    private val context: Context,
    private val onSpeaker: () -> Unit,
) {
    private val manager = context.getSystemService(AudioManager::class.java)
    private var callback: AudioDeviceCallback? = null

    fun start() {
        if (callback != null || manager == null) return
        val watcher =
            object : AudioDeviceCallback() {
                override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) = checkRoute()

                override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) = checkRoute()
            }
        callback = watcher
        manager.registerAudioDeviceCallback(watcher, Handler(Looper.getMainLooper()))
    }

    fun stop() {
        val watcher = callback ?: return
        callback = null
        manager?.unregisterAudioDeviceCallback(watcher)
    }

    private fun checkRoute() {
        if (!OutputRoute.mediaAvoidsSpeaker(context)) onSpeaker()
    }
}
