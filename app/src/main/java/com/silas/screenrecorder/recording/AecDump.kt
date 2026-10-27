package com.silas.screenrecorder.recording

import android.content.Context
import java.io.BufferedOutputStream
import java.io.File
import java.io.OutputStream

/**
 * What the echo canceller saw, written to files so it can be studied away from the phone: the raw microphone, the
 * reference, the cleaned microphone (16-bit mono PCM at 44.1 kHz) and a log with the state of the sources.
 *
 * It only runs while a file named [MARKER] is in the external files folder of the app, so a normal recording
 * writes nothing.
 */
internal class AecDump private constructor(directory: File) {
    private val mic = open(directory, "mic_raw.pcm")
    private val reference = open(directory, "reference.pcm")
    private val clean = open(directory, "clean.pcm")
    private val log = open(directory, "log.csv")

    init {
        log.write("event,frame,detail\n".toByteArray())
    }

    fun frame(
        micFrame: ByteArray,
        referenceFrame: ByteArray,
        cleanFrame: ByteArray,
    ) {
        mic.write(micFrame)
        reference.write(referenceFrame)
        clean.write(cleanFrame)
    }

    fun note(
        event: String,
        frame: Long,
        detail: String,
    ) {
        log.write("$event,$frame,$detail\n".toByteArray())
    }

    fun close() {
        for (stream in listOf(mic, reference, clean, log)) runCatching { stream.close() }
    }

    private fun open(
        directory: File,
        name: String,
    ): OutputStream = BufferedOutputStream(File(directory, name).outputStream(), BUFFER_BYTES)

    companion object {
        private const val MARKER = "aec-dump.enabled"
        private const val FOLDER = "aec-dump"
        private const val BUFFER_BYTES = 64 * 1024

        fun openIfEnabled(context: Context): AecDump? {
            val base = context.getExternalFilesDir(null) ?: return null
            if (!File(base, MARKER).exists()) return null
            val directory = File(base, FOLDER).apply { mkdirs() }
            return runCatching { AecDump(directory) }.getOrNull()
        }
    }
}
