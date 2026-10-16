package com.silas.screenrecorder.recording

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class PcmMixerTest {
    private fun pcm(vararg samples: Int): ByteArray =
        ByteArray(samples.size * 2).also { bytes ->
            samples.forEachIndexed { index, sample ->
                bytes[index * 2] = sample.toByte()
                bytes[index * 2 + 1] = (sample shr 8).toByte()
            }
        }

    private fun mix(
        first: ByteArray,
        second: ByteArray,
        outputSize: Int = maxOf(first.size, second.size),
    ): ByteArray {
        val output = ByteArray(outputSize)
        val written = PcmMixer.mix(first, first.size, second, second.size, output)
        return output.copyOf(written)
    }

    @Test
    fun `samples of both sides are added`() {
        assertArrayEquals(pcm(300, -50, 7), mix(pcm(100, -100, 7), pcm(200, 50, 0)))
    }

    @Test
    fun `a sum above the range saturates at the largest sample`() {
        assertArrayEquals(pcm(32_767), mix(pcm(30_000), pcm(30_000)))
    }

    @Test
    fun `a sum below the range saturates at the smallest sample`() {
        assertArrayEquals(pcm(-32_768), mix(pcm(-30_000), pcm(-30_000)))
    }

    @Test
    fun `the missing samples of the shorter side count as silence`() {
        assertArrayEquals(pcm(15, 22, 33), mix(pcm(11, 22, 33), pcm(4)))
        assertArrayEquals(pcm(15, 22, 33), mix(pcm(4), pcm(11, 22, 33)))
    }

    @Test
    fun `the result is as long as the longer side`() {
        assertEquals(6, mix(pcm(1), pcm(1, 2, 3)).size)
        assertEquals(0, mix(ByteArray(0), ByteArray(0)).size)
    }

    @Test
    fun `a trailing half sample is left out`() {
        assertEquals(2, mix(ByteArray(3), ByteArray(0)).size)
    }

    @Test
    fun `nothing is written past the end of the output`() {
        assertArrayEquals(pcm(3, 3), mix(pcm(1, 1, 1), pcm(2, 2, 2), outputSize = 4))
    }
}
