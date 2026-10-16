package com.silas.screenrecorder.recording

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PcmMixerTest {
    private fun pcm(vararg samples: Int): ByteArray =
        ByteArray(samples.size * 2).also { bytes ->
            samples.forEachIndexed { index, sample ->
                bytes[index * 2] = sample.toByte()
                bytes[index * 2 + 1] = (sample shr 8).toByte()
            }
        }

    private fun samples(bytes: ByteArray): List<Int> =
        List(bytes.size / 2) {
            ((bytes[it * 2 + 1].toInt() shl 8) or (bytes[it * 2].toInt() and 0xFF)).toShort().toInt()
        }

    private fun mix(
        first: ByteArray,
        second: ByteArray,
        firstGain: Float = 1f,
        secondGain: Float = 1f,
        outputSize: Int = maxOf(first.size, second.size),
    ): ByteArray {
        val output = ByteArray(outputSize)
        val written = PcmMixer.mix(first, first.size, firstGain, second, second.size, secondGain, output)
        return output.copyOf(written)
    }

    @Test
    fun `samples of both sides are added`() {
        assertArrayEquals(pcm(300, -50, 7), mix(pcm(100, -100, 7), pcm(200, 50, 0)))
    }

    @Test
    fun `each side gets its own gain`() {
        assertEquals(listOf(2_500 + 300), samples(mix(pcm(1_000), pcm(300), firstGain = 2.5f)))
        assertEquals(listOf(1_000 + 150), samples(mix(pcm(1_000), pcm(300), secondGain = 0.5f)))
    }

    @Test
    fun `a sum above the range is limited instead of wrapping`() {
        val result = samples(mix(pcm(30_000), pcm(30_000)))
        assertTrue(result.single() in 30_000..32_767)
    }

    @Test
    fun `a sum below the range is limited instead of wrapping`() {
        val result = samples(mix(pcm(-30_000), pcm(-30_000)))
        assertTrue(result.single() in -32_768..-30_000)
    }

    @Test
    fun `a huge gain on a full scale peak gets close to the largest sample without passing it`() {
        val positive = samples(mix(pcm(32_767), pcm(), firstGain = 50f)).single()
        val negative = samples(mix(pcm(-32_768), pcm(), firstGain = 50f)).single()

        assertTrue(positive in 32_700..32_767)
        assertTrue(negative in -32_767..-32_700)
    }

    @Test
    fun `louder input never comes out quieter`() {
        val inputs = listOf(20_000, 26_000, 28_000, 31_000, 32_767)
        val levels = inputs.map { samples(mix(pcm(it), pcm(), firstGain = 2.5f)).single() }
        assertEquals(levels.sorted(), levels)
    }

    @Test
    fun `the missing samples of the shorter side count as silence`() {
        assertArrayEquals(pcm(15, 22, 33), mix(pcm(11, 22, 33), pcm(4)))
        assertArrayEquals(pcm(15, 22, 33), mix(pcm(4), pcm(11, 22, 33)))
    }

    @Test
    fun `gain applies to the longer side past the end of the shorter one`() {
        assertEquals(listOf(20, 40, 60), samples(mix(pcm(10, 20, 30), pcm(0), firstGain = 2f)))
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
