package com.silas.screenrecorder.data

import com.silas.screenrecorder.recording.AudioMode
import com.silas.screenrecorder.recording.VideoQuality
import java.io.File
import java.io.StringReader
import java.util.Properties

/** What was chosen when a recording was made; stored in a small file next to the video. */
data class RecordingMetadata(val quality: VideoQuality, val audioMode: AudioMode) {
    fun serialize(): String = "$KEY_QUALITY=${quality.name}\n$KEY_AUDIO=${audioMode.name}\n"

    companion object {
        private const val KEY_QUALITY = "quality"
        private const val KEY_AUDIO = "audio"
        private const val EXTENSION = ".meta"

        /** The name of the removed mode that recorded the microphone and the device audio together. */
        private const val LEGACY_MIC_AND_DEVICE = "BOTH"

        fun fileFor(video: File): File = File(video.parentFile, video.name + EXTENSION)

        /** Returns null for anything that is not complete, valid metadata. */
        fun parse(text: String): RecordingMetadata? {
            val properties = Properties()
            try {
                properties.load(StringReader(text))
            } catch (_: IllegalArgumentException) {
                return null
            }
            val quality =
                properties.getProperty(KEY_QUALITY)?.let { name ->
                    VideoQuality.entries.firstOrNull { it.name == name }
                }
            val audio =
                properties.getProperty(KEY_AUDIO)?.let { name ->
                    if (name == LEGACY_MIC_AND_DEVICE) {
                        AudioMode.MIC
                    } else {
                        AudioMode.entries.firstOrNull { it.name == name }
                    }
                }
            return if (quality != null && audio != null) RecordingMetadata(quality, audio) else null
        }
    }
}
