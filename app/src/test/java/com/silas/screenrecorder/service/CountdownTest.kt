package com.silas.screenrecorder.service

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CountdownTest {
    @Test
    fun `it ticks once per second, from the full length down to one`() =
        runTest {
            val ticks = mutableListOf<Int>()

            runCountdown(3) { ticks += it }

            assertEquals(listOf(3, 2, 1), ticks)
            assertEquals(3_000L, currentTime)
        }

    @Test
    fun `each number is shown for a whole second`() =
        runTest {
            val ticks = mutableListOf<Int>()
            val job = launch { runCountdown(3) { ticks += it } }

            runCurrent()
            assertEquals(listOf(3), ticks)

            advanceTimeBy(999)
            runCurrent()
            assertEquals(listOf(3), ticks)

            advanceTimeBy(1)
            runCurrent()
            assertEquals(listOf(3, 2), ticks)

            advanceUntilIdle()
            assertEquals(listOf(3, 2, 1), ticks)
            job.join()
        }

    @Test
    fun `zero seconds neither ticks nor waits`() =
        runTest {
            val ticks = mutableListOf<Int>()

            runCountdown(0) { ticks += it }

            assertEquals(emptyList<Int>(), ticks)
            assertEquals(0L, currentTime)
        }

    @Test
    fun `cancelling stops the ticks`() =
        runTest {
            val ticks = mutableListOf<Int>()
            val job = launch { runCountdown(5) { ticks += it } }
            runCurrent()
            advanceTimeBy(1_000)
            runCurrent()

            job.cancel()
            advanceUntilIdle()

            assertEquals(listOf(5, 4), ticks)
        }
}
