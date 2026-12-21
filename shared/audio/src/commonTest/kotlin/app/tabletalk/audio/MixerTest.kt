package app.tabletalk.audio

import kotlin.test.Test
import kotlin.test.assertContentEquals

class MixerTest {
    private val ownId = 7
    private val mixer = Mixer(ownSenderId = ownId)
    private val out = ShortArray(AudioFormat.SAMPLES_PER_FRAME)

    private fun voice(value: Int) = ShortArray(AudioFormat.SAMPLES_PER_FRAME) { value.toShort() }

    @Test
    fun thisPhonesOwnVoiceIsNeverInTheMix() {
        mixer.mix(mapOf(ownId to voice(1000), 2 to voice(5)), out)

        assertContentEquals(voice(5), out)
    }

    @Test
    fun twoTalkersAreSummedSampleBySample() {
        val first = ShortArray(AudioFormat.SAMPLES_PER_FRAME) { it.toShort() }
        val second = ShortArray(AudioFormat.SAMPLES_PER_FRAME) { (-3 * it).toShort() }

        mixer.mix(mapOf(1 to first, 2 to second), out)

        assertContentEquals(ShortArray(AudioFormat.SAMPLES_PER_FRAME) { (-2 * it).toShort() }, out)
    }

    @Test
    fun aSumPastFullScaleIsClippedNotWrapped() {
        val cases =
            listOf(
                Triple(30_000, 30_000, Short.MAX_VALUE.toInt()),
                Triple(-30_000, -30_000, Short.MIN_VALUE.toInt()),
                Triple(Short.MAX_VALUE.toInt(), 1, Short.MAX_VALUE.toInt()),
                Triple(Short.MIN_VALUE.toInt(), -1, Short.MIN_VALUE.toInt()),
            )
        for ((a, b, expected) in cases) {
            mixer.mix(mapOf(1 to voice(a), 2 to voice(b)), out)

            assertContentEquals(voice(expected), out, "$a + $b")
        }
    }

    @Test
    fun aSumExactlyAtFullScaleIsNotChanged() {
        mixer.mix(mapOf(1 to voice(Short.MAX_VALUE - 1), 2 to voice(1)), out)
        assertContentEquals(voice(Short.MAX_VALUE.toInt()), out)

        mixer.mix(mapOf(1 to voice(Short.MIN_VALUE + 1), 2 to voice(-1)), out)
        assertContentEquals(voice(Short.MIN_VALUE.toInt()), out)
    }

    @Test
    fun aloneAtTheTableTheMixIsSilence() {
        out.fill(9)

        mixer.mix(mapOf(ownId to voice(1000)), out)

        assertContentEquals(voice(0), out)
    }

    @Test
    fun noVoicesAtAllIsSilence() {
        out.fill(9)

        mixer.mix(emptyMap(), out)

        assertContentEquals(voice(0), out)
    }
}
