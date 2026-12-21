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
    fun concealWithTheNextFrameRecoversTheMissingBlock() {
        val following = ShortArray(AudioFormat.SAMPLES_PER_FRAME) { (it + 7).toShort() }
        encoder.encode(pcm)
        val nextFrame = encoder.encode(following)
        val out = ShortArray(AudioFormat.SAMPLES_PER_FRAME)

        decoder.conceal(out, nextFrame)
        assertContentEquals(pcm, out)

        decoder.decode(nextFrame, out)
        assertContentEquals(following, out)
    }
}
