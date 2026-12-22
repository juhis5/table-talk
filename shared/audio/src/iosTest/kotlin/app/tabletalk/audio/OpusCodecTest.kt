package app.tabletalk.audio

import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val TONE_HZ = 440
private const val TONE_AMPLITUDE = 8_000
private const val TONE_FRAMES = 50

// Skips the codec's start, where it is still adapting to the signal.
private const val SETTLED_FRAMES = 20

private const val TONE_PERIOD_SAMPLES = AudioFormat.SAMPLE_RATE_HZ / TONE_HZ

class OpusCodecTest {
    private val encoder = OpusEncoder()
    private val decoder = OpusDecoder()
    private val tone =
        ShortArray(TONE_FRAMES * AudioFormat.SAMPLES_PER_FRAME) {
            (TONE_AMPLITUDE * sin(2 * PI * TONE_HZ * it / AudioFormat.SAMPLE_RATE_HZ)).toInt().toShort()
        }
    private val frames = encodeTone()

    @AfterTest
    fun closeCodec() {
        encoder.close()
        decoder.close()
    }

    @Test
    fun aToneSurvivesTheRoundTrip() {
        val decoded = frames.flatMap { play(it).toList() }.toShortArray()

        assertTrue(similarity(decoded) > 0.95, "similarity ${similarity(decoded)}")
        assertEquals(1.0, rms(decoded.settled()) / rms(tone.settled()), absoluteTolerance = 0.1)
    }

    @Test
    fun framesStayNearTheBitrate() {
        val bytesPerFrame = frames.drop(SETTLED_FRAMES).map { it.size }.average()

        val bitsPerSecond = bytesPerFrame * 8 * 1000 / AudioFormat.FRAME_MILLIS
        assertTrue(bitsPerSecond in 16_000.0..32_000.0, "$bitsPerSecond bit/s")
    }

    @Test
    fun aMissingFrameIsConcealedInFull() {
        frames.take(SETTLED_FRAMES).forEach(::play)

        val concealed = conceal()

        val quarters = concealed.toList().chunked(AudioFormat.SAMPLES_PER_FRAME / 4) { it.toShortArray() }
        quarters.forEach { assertTrue(rms(it) > rms(tone.settled()) / 2, "level ${rms(it)}") }
    }

    @Test
    fun theNextFrameRecoversALostOne() {
        // The tone starts in the lost frame, so plain concealment has nothing to go on.
        val onset = List(SETTLED_FRAMES) { encoder.encode(ShortArray(AudioFormat.SAMPLES_PER_FRAME)) } + encodeTone()
        val beforeLoss = onset.take(SETTLED_FRAMES)
        val afterLoss = onset[SETTLED_FRAMES + 1]

        beforeLoss.forEach(::play)
        val recovered = conceal(afterLoss)

        OpusDecoder().use { other ->
            val pcm = ShortArray(AudioFormat.SAMPLES_PER_FRAME)
            beforeLoss.forEach { other.decode(it, pcm) }
            other.conceal(pcm)
            assertTrue(rms(recovered) > 2 * rms(pcm), "${rms(recovered)} vs ${rms(pcm)}")
        }
    }

    @Test
    fun aFrameThatIsNotTenMillisOfOpusIsConcealed() {
        val empty = byteArrayOf()
        val malformed = byteArrayOf(3, 0)
        // Configuration 29 of RFC 6716 table 2: 5 ms of fullband CELT.
        val fiveMillis = byteArrayOf((29 shl 3).toByte(), 1, 2, 3)
        frames.take(SETTLED_FRAMES).forEach(::play)

        OpusDecoder().use { other ->
            val lost = ShortArray(AudioFormat.SAMPLES_PER_FRAME)
            frames.take(SETTLED_FRAMES).forEach { other.decode(it, lost) }
            for (bad in listOf(empty, malformed, fiveMillis)) {
                other.conceal(lost)
                assertContentEquals(lost, play(bad), "played ${bad.size} bytes")
                other.conceal(lost)
                assertContentEquals(lost, conceal(nextFrame = bad), "recovered from ${bad.size} bytes")
            }
        }
    }

    private fun encodeTone(): List<ByteArray> {
        val blocks = tone.toList().chunked(AudioFormat.SAMPLES_PER_FRAME)
        return blocks.map { encoder.encode(it.toShortArray()) }
    }

    private fun play(frame: ByteArray) = ShortArray(AudioFormat.SAMPLES_PER_FRAME).also { decoder.decode(frame, it) }

    private fun conceal(nextFrame: ByteArray? = null): ShortArray {
        val pcm = ShortArray(AudioFormat.SAMPLES_PER_FRAME)
        decoder.conceal(pcm, nextFrame)
        return pcm
    }

    /** The highest correlation of [decoded] with the tone. Any codec delay equals one within a period. */
    private fun similarity(decoded: ShortArray): Double {
        val heard = decoded.settled()
        return (0..TONE_PERIOD_SAMPLES).maxOf { delay ->
            val sent = tone.copyOfRange(tone.size - heard.size - delay, tone.size - delay)
            heard.indices.sumOf { heard[it].toDouble() * sent[it] } / (heard.size * rms(heard) * rms(sent))
        }
    }

    private fun ShortArray.settled() = copyOfRange(SETTLED_FRAMES * AudioFormat.SAMPLES_PER_FRAME, size)

    private fun rms(samples: ShortArray) = sqrt(samples.sumOf { it.toDouble() * it } / samples.size)
}
