package com.silas.screenrecorder.recording

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build

/**
 * Tells whether the sound of other apps stays out of the room. The microphone hears the speaker, and nothing in
 * the app can take that sound out of the recording again, so recording the microphone needs headphones.
 */
internal object OutputRoute {
    /** True when media does not play through the speaker of the device (or its earpiece). */
    fun mediaAvoidsSpeaker(context: Context): Boolean {
        val manager = context.getSystemService(AudioManager::class.java) ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val media = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build()
            routeAvoidsSpeaker(manager.getAudioDevicesForAttributes(media).map { it.type })
        } else {
            val outputs = manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).map { it.type }
            headphonesAmong(outputs)
        }
    }

    /** [route] is where the system sends media right now: it must go somewhere and not to a speaker. */
    fun routeAvoidsSpeaker(route: Collection<Int>): Boolean = route.isNotEmpty() && route.none { it in SPEAKER_TYPES }

    /** Before Android 13 the route cannot be asked for, but connected headphones always take the media. */
    fun headphonesAmong(outputs: Collection<Int>): Boolean = outputs.any { it in HEADPHONE_TYPES }

    // The type numbers of AudioDeviceInfo, written out because some of them came with later versions of Android.
    private const val TYPE_EARPIECE = AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
    private const val TYPE_SPEAKER = AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
    private const val TYPE_SPEAKER_SAFE = 24
    private const val TYPE_BLE_SPEAKER = 27
    private const val TYPE_WIRED_HEADSET = AudioDeviceInfo.TYPE_WIRED_HEADSET
    private const val TYPE_WIRED_HEADPHONES = AudioDeviceInfo.TYPE_WIRED_HEADPHONES
    private const val TYPE_BLUETOOTH_SCO = AudioDeviceInfo.TYPE_BLUETOOTH_SCO
    private const val TYPE_BLUETOOTH_A2DP = AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
    private const val TYPE_USB_HEADSET = 22
    private const val TYPE_HEARING_AID = 23
    private const val TYPE_BLE_HEADSET = 26

    val SPEAKER_TYPES = setOf(TYPE_EARPIECE, TYPE_SPEAKER, TYPE_SPEAKER_SAFE, TYPE_BLE_SPEAKER)

    val HEADPHONE_TYPES =
        setOf(
            TYPE_WIRED_HEADSET,
            TYPE_WIRED_HEADPHONES,
            TYPE_BLUETOOTH_SCO,
            TYPE_BLUETOOTH_A2DP,
            TYPE_USB_HEADSET,
            TYPE_HEARING_AID,
            TYPE_BLE_HEADSET,
        )
}
