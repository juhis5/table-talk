package app.tabletalk.audio

import kotlin.test.Test
import kotlin.test.assertContentEquals

class FakeCodecTest {
    private val encoder = FakeFrameEncoder()
    private val decoder = FakeFrameDecoder()
    private val pcm = ShortArray(AudioFormat.SAMPLES_PER_FRAME) { (it - 200).toShort() }

    @Test
    fun decodingAnEncodedFrameGivesBackThePcm() {
        val out = ShortArray(AudioFormat.SAMPLES_PER_FRAME)

        decoder.decode(encoder.encode(pcm), out)

        assertContentEquals(pcm, out)
    }

    @Test
    fun concealWithoutTheNextFrameProducesSilence() {
        val out = ShortArray(AudioFormat.SAMPLES_PER_FRAME) { 5 }

        decoder.conceal(out)

        assertContentEquals(ShortArray(AudioFormat.SAMPLES_PER_FRAME), out)
    }

    @Test
    fun concealWithTheNextFrameRecoversFromIt() {
        val out = ShortArray(AudioFormat.SAMPLES_PER_FRAME)

        decoder.conceal(out, nextFrame = encoder.encode(pcm))

        assertContentEquals(pcm, out)
    }
}
