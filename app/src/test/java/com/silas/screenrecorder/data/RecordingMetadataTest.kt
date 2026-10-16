package com.silas.screenrecorder.data

import com.silas.screenrecorder.recording.AudioMode
import com.silas.screenrecorder.recording.VideoQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecordingMetadataTest {
    @Test
    fun `metadata survives a round trip through text`() {
        for (quality in VideoQuality.entries) {
            for (audio in AudioMode.entries) {
                val metadata = RecordingMetadata(quality, audio)

                assertEquals(metadata, RecordingMetadata.parse(metadata.serialize()))
            }
        }
    }

    @Test
    fun `a recording of the removed microphone and device mode is read as a microphone one`() {
        val metadata = RecordingMetadata.parse("quality=P720\naudio=BOTH\n")

        assertEquals(RecordingMetadata(VideoQuality.P720, AudioMode.MIC), metadata)
    }

    @Test
    fun `text without the expected keys is not metadata`() {
        assertNull(RecordingMetadata.parse(""))
        assertNull(RecordingMetadata.parse("quality=P720"))
        assertNull(RecordingMetadata.parse("audio=MIC"))
    }

    @Test
    fun `unknown values are not metadata`() {
        assertNull(RecordingMetadata.parse("quality=8K\naudio=MIC"))
        assertNull(RecordingMetadata.parse("quality=P720\naudio=SURROUND"))
    }

    @Test
    fun `garbage is not metadata`() {
        assertNull(RecordingMetadata.parse("\u0000\u0001 not a properties file ==="))
    }
}
