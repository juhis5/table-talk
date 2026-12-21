package app.tabletalk.audio

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FakeAudioPlayoutTest {
    private val playout = FakeAudioPlayout(capacityFrames = 2)

    private fun frame(value: Int) = ShortArray(AudioFormat.SAMPLES_PER_FRAME) { value.toShort() }

    @Test
    fun writeRecordsFramesAndCountsBufferedSamples() {
        assertTrue(playout.write(frame(1)))

        assertEquals(AudioFormat.SAMPLES_PER_FRAME, playout.bufferedSamples)
        assertContentEquals(frame(1), playout.written.single())
    }

    @Test
    fun writeReturnsFalseAndDropsTheFrameWhenTheRingIsFull() {
        playout.write(frame(1))
        playout.write(frame(2))

        assertFalse(playout.write(frame(3)))
        assertEquals(2, playout.written.size)
    }

    @Test
    fun theOutputCallbackFreeingSpaceLetsWritesSucceedAgain() {
        playout.write(frame(1))
        playout.write(frame(2))
        playout.playOneFrame()

        assertEquals(AudioFormat.SAMPLES_PER_FRAME, playout.bufferedSamples)
        assertTrue(playout.write(frame(3)))
    }
}
