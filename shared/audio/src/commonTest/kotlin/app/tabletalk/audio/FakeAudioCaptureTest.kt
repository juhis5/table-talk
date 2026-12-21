package app.tabletalk.audio

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FakeAudioCaptureTest {
    private val capture = FakeAudioCapture()

    @Test
    fun readReturnsFalseAndLeavesTheFrameUntouchedUntilAFullFrameIsBuffered() {
        capture.feed(ShortArray(AudioFormat.SAMPLES_PER_FRAME - 1) { 7 })
        val frame = ShortArray(AudioFormat.SAMPLES_PER_FRAME) { -1 }

        assertFalse(capture.read(frame))
        assertTrue(frame.all { it == (-1).toShort() })
    }

    @Test
    fun readFillsOneFrameAtATimeInOrder() {
        val size = AudioFormat.SAMPLES_PER_FRAME
        capture.feed(ShortArray(size * 2) { (it / size + 1).toShort() })
        val frame = ShortArray(AudioFormat.SAMPLES_PER_FRAME)

        assertTrue(capture.read(frame))
        assertContentEquals(ShortArray(AudioFormat.SAMPLES_PER_FRAME) { 1 }, frame)
        assertTrue(capture.read(frame))
        assertContentEquals(ShortArray(AudioFormat.SAMPLES_PER_FRAME) { 2 }, frame)
        assertFalse(capture.read(frame))
    }
}
