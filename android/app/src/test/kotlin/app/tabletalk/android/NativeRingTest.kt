package app.tabletalk.android

import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NativeRingTest {
    @Test
    fun blocksComeOutInOrderAsTheRingWrapsAround() =
        NativeRing(capacitySamples = 8).use { ring ->
            val pcm = ShortArray(3)
            repeat(10) { block ->
                val written = shorts(block * 3, block * 3 + 1, block * 3 + 2)

                assertTrue(ring.write(written))
                assertTrue(ring.read(pcm))

                assertContentEquals(written, pcm)
            }
        }

    @Test
    fun readingMoreThanIsBufferedLeavesTheBlockUntouched() =
        NativeRing(capacitySamples = 8).use { ring ->
            ring.write(shorts(1, 2))
            val pcm = shorts(7, 7, 7)

            assertFalse(ring.read(pcm))

            assertContentEquals(shorts(7, 7, 7), pcm)
            assertEquals(2, ring.bufferedSamples)
        }

    @Test
    fun aBlockWithoutRoomIsDroppedWhole() =
        NativeRing(capacitySamples = 8).use { ring ->
            ring.write(shorts(1, 2, 3, 4, 5, 6))

            assertFalse(ring.write(shorts(7, 8, 9)))

            assertEquals(6, ring.bufferedSamples)
        }

    @Test
    fun clearingEmptiesTheRing() =
        NativeRing(capacitySamples = 8).use { ring ->
            ring.write(shorts(1, 2, 3))

            ring.clear()

            assertEquals(0, ring.bufferedSamples)
            assertFalse(ring.read(ShortArray(1)))
        }

    @Test
    fun anOutputUnderrunPlaysSilenceForTheMissingPart() =
        NativeRing(capacitySamples = 8).use { ring ->
            ring.write(shorts(1, 2))
            val played = shorts(7, 7, 7, 7)

            RingCallbackSide.play(ring.handle, played)

            assertContentEquals(shorts(1, 2, 0, 0), played)
        }

    @Test
    fun aCaptureOverrunDropsTheNewSamples() =
        NativeRing(capacitySamples = 8).use { ring ->
            RingCallbackSide.capture(ring.handle, shorts(1, 2, 3, 4, 5, 6))
            RingCallbackSide.capture(ring.handle, shorts(7, 8, 9, 10))
            val pcm = ShortArray(8)

            assertTrue(ring.read(pcm))

            assertContentEquals(shorts(1, 2, 3, 4, 5, 6, 7, 8), pcm)
            assertEquals(0, ring.bufferedSamples)
        }

    @Test
    fun everyBlockCrossesToAnotherThreadWholeAndInOrder() =
        NativeRing(capacitySamples = 8).use { ring ->
            val blocks = 20_000
            val producer =
                thread {
                    repeat(blocks) { block ->
                        val pcm = ShortArray(3) { block.toShort() }
                        while (!ring.write(pcm) && !Thread.currentThread().isInterrupted) Thread.onSpinWait()
                    }
                }
            val pcm = ShortArray(3)

            try {
                repeat(blocks) { block ->
                    while (!ring.read(pcm)) Thread.onSpinWait()
                    assertContentEquals(ShortArray(3) { block.toShort() }, pcm)
                }
            } finally {
                // Ends the producer after a failed assertion too, before the ring is freed under it.
                producer.interrupt()
                producer.join()
            }
        }
}

private fun shorts(vararg values: Int) = ShortArray(values.size) { values[it].toShort() }
