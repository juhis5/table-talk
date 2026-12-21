package app.tabletalk.audio

/**
 * Builds the **Mix** this phone plays: every other **Participant's** decoded voice added together.
 * Never includes this phone's own voice (README hard requirement 5).
 *
 * Runs on the shared audio-processing thread every [AudioFormat.FRAME_MILLIS] ms, so [mix]
 * allocates nothing. Not thread-safe.
 *
 * @property ownSenderId this phone's protocol sender id (docs/PROTOCOL.md).
 */
class Mixer(
    private val ownSenderId: Int,
) {
    /**
     * Writes the **Mix** of [voices] into [out], clipping each sample at full scale.
     *
     * [voices] maps a sender id to that **Talker's** decoded frame. Every frame and [out] hold
     * [AudioFormat.SAMPLES_PER_FRAME] samples. Writes silence when no other voice is present.
     */
    fun mix(
        voices: Map<Int, ShortArray>,
        out: ShortArray,
    ) {
        for (i in 0 until AudioFormat.SAMPLES_PER_FRAME) {
            var sum = 0
            for ((senderId, voice) in voices) {
                if (senderId != ownSenderId) sum += voice[i]
            }
            out[i] = sum.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }
}
