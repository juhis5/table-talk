package app.tabletalk.audio

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FakeAudioOutputTest {
    private val output = FakeAudioOutput(capacityBlocks = 2)

    private fun block(value: Int) = ShortArray(AudioFormat.SAMPLES_PER_FRAME) { value.toShort() }

    @Test
    fun writeQueuesTheSamplesForTheOutputCallback() {
        assertTrue(output.write(block(1)))

        assertEquals(AudioFormat.SAMPLES_PER_FRAME, output.bufferedSamples)
        assertContentEquals(block(1), output.written.single())
    }

    @Test
    fun writeTakesOneFrameFromALargerBuffer() {
        val larger = ShortArray(AudioFormat.SAMPLES_PER_FRAME + 1) { if (it == AudioFormat.SAMPLES_PER_FRAME) 2 else 1 }

        output.write(larger)

        assertContentEquals(block(1), output.written.single())
    }

    @Test
    fun writeReturnsFalseAndDropsTheSamplesWhenTheRingIsFull() {
        output.write(block(1))
        output.write(block(2))

        assertFalse(output.write(block(3)))
        assertEquals(2, output.written.size)
    }

    @Test
    fun theOutputCallbackFreeingSpaceLetsWritesSucceedAgain() {
        output.write(block(1))
        output.write(block(2))
        output.playOneBlock()

        assertEquals(AudioFormat.SAMPLES_PER_FRAME, output.bufferedSamples)
        assertTrue(output.write(block(3)))
    }

    @Test
    fun stopEmptiesTheRing() {
        output.write(block(1))

        output.stop()

        assertEquals(0, output.bufferedSamples)
    }
}
