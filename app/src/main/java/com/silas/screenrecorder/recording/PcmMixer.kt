package com.silas.screenrecorder.recording

/** Mixes two mono streams of 16-bit little-endian PCM into one. */
internal object PcmMixer {
    private const val BYTES_PER_SAMPLE = 2

    /**
     * Writes the saturated sum of [first] and [second] into [output] and returns how many bytes
     * it wrote. A side that delivered fewer bytes counts as silence for the rest, so the result
     * is as long as the longer side (whole samples only, and never more than [output] holds).
     */
    fun mix(
        first: ByteArray,
        firstSize: Int,
        second: ByteArray,
        secondSize: Int,
        output: ByteArray,
    ): Int {
        val samples = minOf(maxOf(firstSize, secondSize), output.size) / BYTES_PER_SAMPLE
        for (sample in 0 until samples) {
            val offset = sample * BYTES_PER_SAMPLE
            val sum = sampleAt(first, firstSize, offset) + sampleAt(second, secondSize, offset)
            val clipped = sum.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            output[offset] = clipped.toByte()
            output[offset + 1] = (clipped shr Byte.SIZE_BITS).toByte()
        }
        return samples * BYTES_PER_SAMPLE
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
