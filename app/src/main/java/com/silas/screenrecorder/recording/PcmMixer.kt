package com.silas.screenrecorder.recording

import kotlin.math.abs
import kotlin.math.roundToInt

/** Mixes two mono streams of 16-bit little-endian PCM into one. */
internal object PcmMixer {
    private const val BYTES_PER_SAMPLE = 2
    private const val KNEE = 26_000f
    private const val HEADROOM = Short.MAX_VALUE - KNEE

    /**
     * Writes the gained sum of [first] and [second] into [output] and returns how many bytes
     * it wrote. A side that delivered fewer bytes counts as silence for the rest, so the result
     * is as long as the longer side (whole samples only, and never more than [output] holds).
     * Peaks go through a soft limiter instead of wrapping around or clipping hard.
     */
    fun mix(
        first: ByteArray,
        firstSize: Int,
        firstGain: Float,
        second: ByteArray,
        secondSize: Int,
        secondGain: Float,
        output: ByteArray,
    ): Int {
        val samples = minOf(maxOf(firstSize, secondSize), output.size) / BYTES_PER_SAMPLE
        for (sample in 0 until samples) {
            val offset = sample * BYTES_PER_SAMPLE
            val sum = sampleAt(first, firstSize, offset) * firstGain + sampleAt(second, secondSize, offset) * secondGain
            val limited = limit(sum).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            output[offset] = limited.toByte()
            output[offset + 1] = (limited shr Byte.SIZE_BITS).toByte()
        }
        return samples * BYTES_PER_SAMPLE
    }

    /** Linear up to [KNEE], then bends towards the largest sample without ever reaching past it. */
    private fun limit(value: Float): Float {
        val magnitude = abs(value)
        if (magnitude <= KNEE) return value
        val over = magnitude - KNEE
        val limited = KNEE + HEADROOM * over / (over + HEADROOM)
        return if (value < 0f) -limited else limited
    }

    private fun sampleAt(
        pcm: ByteArray,
        size: Int,
        offset: Int,
    ): Int =
        if (offset + 1 >= size) {
            0
        } else {
            ((pcm[offset + 1].toInt() shl Byte.SIZE_BITS) or (pcm[offset].toInt() and 0xFF)).toShort().toInt()
        }
}
