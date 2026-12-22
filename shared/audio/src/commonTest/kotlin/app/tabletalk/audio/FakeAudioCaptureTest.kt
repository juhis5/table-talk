package app.tabletalk.audio

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FakeAudioCaptureTest {
    private val capture = FakeAudioCapture()

    @Test
    fun readReturnsFalseAndLeavesPcmUntouchedUntilABlockIsBuffered() {
        capture.feed(ShortArray(AudioFormat.SAMPLES_PER_FRAME - 1) { 7 })
        val pcm = ShortArray(AudioFormat.SAMPLES_PER_FRAME) { -1 }

        assertFalse(capture.read(pcm))
        assertTrue(pcm.all { it == (-1).toShort() })

        capture.feed(ShortArray(1) { 8 })
        assertTrue(capture.read(pcm))
        val last = AudioFormat.SAMPLES_PER_FRAME - 1
        assertContentEquals(ShortArray(last + 1) { if (it < last) 7 else 8 }, pcm)
    }

    @Test
    fun stopEmptiesTheRing() {
        capture.feed(ShortArray(AudioFormat.SAMPLES_PER_FRAME) { 7 })

        capture.stop()

        assertFalse(capture.read(ShortArray(AudioFormat.SAMPLES_PER_FRAME)))
    }

    @Test
    fun readFillsOneBlockAtATimeInOrder() {
        val size = AudioFormat.SAMPLES_PER_FRAME
        capture.feed(ShortArray(size * 2) { (it / size + 1).toShort() })
        val pcm = ShortArray(AudioFormat.SAMPLES_PER_FRAME)

        assertTrue(capture.read(pcm))
        assertContentEquals(ShortArray(AudioFormat.SAMPLES_PER_FRAME) { 1 }, pcm)
        assertTrue(capture.read(pcm))
        assertContentEquals(ShortArray(AudioFormat.SAMPLES_PER_FRAME) { 2 }, pcm)
        assertFalse(capture.read(pcm))
    }
}
