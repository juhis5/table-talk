package app.tabletalk.android

import app.tabletalk.audio.AudioFormat
import kotlin.math.PI
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class OpusCodecTest {
    @Test
    fun aToneSurvivesEncodingAndDecoding() {
        val input = tone(frames = 50)

        val output = roundTrip(input)

        val snr = bestSnrDb(input, output)
        assertTrue(snr > MIN_SNR_DB, "SNR was $snr dB")
    }

    @Test
    fun framesAverageAboutTheTargetBitrate() {
        val frames = encode(tone(frames = 100))

        val averageBytes = frames.sumOf { it.size } / frames.size

        // 24 kbps is 30 bytes per 10 ms frame.
        assertTrue(averageBytes in 20..40, "Frames averaged $averageBytes bytes")
    }

    @Test
    fun aMissingFrameIsConcealedForItsWholeLength() {
        afterATone { decoder ->
            val pcm = ShortArray(FRAME)

            decoder.conceal(pcm)

            assertAudibleThroughout(pcm)
        }
    }

    @Test
    fun aCorruptFrameIsConcealed() {
        val corrupt =
            listOf(
                byteArrayOf(),
                // Claims 63 frames in one packet (RFC 6716 section 3.2.5).
                byteArrayOf(-1, -1),
                // A well-formed packet of 20 ms, twice our frame.
                byteArrayOf(0x08, 0, 0),
                ByteArray(5_000) { 0x55 },
            )
        for (frame in corrupt) {
            afterATone { decoder ->
                val decoded = ShortArray(FRAME)
                val recovered = ShortArray(FRAME)

                decoder.decode(frame, decoded)
                decoder.conceal(recovered, frame)

                assertAudibleThroughout(decoded)
                assertAudibleThroughout(recovered)
            }
        }
    }

    @Test
    fun theNextFrameRecoversALostOneBetterThanConcealment() {
        // A tone that starts in the lost frame: nothing before it lets concealment guess it.
        val lost = 20
        val input = tone(frames = 30).also { it.fill(0, toIndex = lost * FRAME) }
        val frames = encode(input)

        fun errorWhenLost(useNextFrame: Boolean): Double {
            val output = ShortArray(input.size)
            val pcm = ShortArray(FRAME)
            OpusDecoder().use { decoder ->
                frames.forEachIndexed { index, frame ->
                    if (index == lost) {
                        decoder.conceal(pcm, frames[index + 1].takeIf { useNextFrame })
                    } else {
                        decoder.decode(frame, pcm)
                    }
                    pcm.copyInto(output, index * FRAME)
                }
            }
            // The decoder's delay puts the end of the lost audio at the start of the next block.
            val block = lost * FRAME until (lost + 2) * FRAME
            return rms(block.map { (output[it] - input.getOrElse(it - LOOKAHEAD_SAMPLES) { 0 }).toDouble() })
        }

        val concealed = errorWhenLost(useNextFrame = false)
        val recovered = errorWhenLost(useNextFrame = true)

        assertTrue(recovered < concealed * 0.7, "Error $recovered with the next frame, $concealed without")
    }

    @Test
    fun aClosedCodecOrAWrongBlockSizeIsAProgrammingError() {
        val pcm = ShortArray(FRAME)
        val encoder = OpusEncoder()
        val decoder = OpusDecoder()
        val frame = encoder.encode(pcm)

        assertFailsWith<IllegalArgumentException> { encoder.encode(ShortArray(FRAME - 1)) }
        assertFailsWith<IllegalArgumentException> { decoder.decode(frame, ShortArray(FRAME * 2)) }
        assertFailsWith<IllegalArgumentException> { decoder.conceal(ShortArray(0)) }
        repeat(2) {
            encoder.close()
            decoder.close()
        }
        assertFailsWith<IllegalStateException> { encoder.encode(pcm) }
        assertFailsWith<IllegalStateException> { decoder.decode(frame, pcm) }
        assertFailsWith<IllegalStateException> { decoder.conceal(pcm) }
    }
}

private const val FRAME = AudioFormat.SAMPLES_PER_FRAME
private const val TONE_HZ = 440.0
private const val AMPLITUDE = 8000.0
private const val MIN_SNR_DB = 15.0

// Opus delays its output by a few milliseconds; 20 ms covers the look-ahead with room to spare.
private const val MAX_DELAY_SAMPLES = FRAME * 2

// libopus 1.6.1's look-ahead for VOIP at 48 kHz: 6.5 ms.
private const val LOOKAHEAD_SAMPLES = 312

private fun tone(frames: Int) =
    ShortArray(frames * FRAME) {
        (AMPLITUDE * sin(2 * PI * TONE_HZ * it / AudioFormat.SAMPLE_RATE_HZ)).toInt().toShort()
    }

private fun encode(input: ShortArray): List<ByteArray> =
    OpusEncoder().use { encoder ->
        input.indices.step(FRAME).map { encoder.encode(input.copyOfRange(it, it + FRAME)) }
    }

private fun roundTrip(input: ShortArray): ShortArray {
    val output = ShortArray(input.size)
    val pcm = ShortArray(FRAME)
    OpusDecoder().use { decoder ->
        encode(input).forEachIndexed { index, frame ->
            decoder.decode(frame, pcm)
            pcm.copyInto(output, index * FRAME)
        }
    }
    return output
}

/** Runs [check] on a decoder that has just played half a second of tone. */
private fun afterATone(check: (OpusDecoder) -> Unit) =
    OpusDecoder().use { decoder ->
        val pcm = ShortArray(FRAME)
        encode(tone(frames = 50)).forEach { decoder.decode(it, pcm) }
        check(decoder)
    }

private fun assertAudibleThroughout(pcm: ShortArray) {
    for (half in listOf(0 until FRAME / 2, FRAME / 2 until FRAME)) {
        val level = rms(half.map { pcm[it].toDouble() })
        assertTrue(level > AMPLITUDE / 100, "Level $level in samples $half")
    }
}

/** The signal-to-noise ratio at the delay that fits best, skipping the first frames' warm-up. */
private fun bestSnrDb(
    input: ShortArray,
    output: ShortArray,
): Double {
    val compared = FRAME * 5 until input.size - MAX_DELAY_SAMPLES
    val signal = rms(compared.map { input[it].toDouble() })
    val noise =
        (0..MAX_DELAY_SAMPLES).minOf { delay ->
            rms(compared.map { (output[it + delay] - input[it]).toDouble() })
        }
    return 20 * log10(signal / noise)
}

private fun rms(samples: List<Double>) = sqrt(samples.sumOf { it * it } / samples.size)
