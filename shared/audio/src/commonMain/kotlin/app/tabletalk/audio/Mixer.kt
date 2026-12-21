package app.tabletalk.audio

/**
 * Builds the **Mix** this phone plays: every other **Participant's** decoded voice added together.
 * Never includes this phone's own voice (README hard requirement 5). [ownSenderId] is this
 * phone's protocol sender id (docs/PROTOCOL.md).
 *
 * Runs on the shared audio-processing thread every [AudioFormat.FRAME_MILLIS] ms. The Mixer owns
 * one accumulator and reuses it, so [mix] allocates no arrays and nothing per sample. Walking the
 * voices map may allocate one iterator per call. Not thread-safe.
 */
class Mixer(
    private val ownSenderId: Int,
) {
    private val sums = IntArray(AudioFormat.SAMPLES_PER_FRAME)

    /**
     * Writes the **Mix** of [voices] into [out], clipping each sample at full scale.
     *
     * [voices] maps a sender id to that **Talker's** decoded frame. The caller keeps one reusable
     * map of decoded buffers per sender, so no map is built per tick. Every frame and [out] must
     * hold [AudioFormat.SAMPLES_PER_FRAME] samples. Writes silence when no other voice is present.
     */
    fun mix(
        voices: Map<Int, ShortArray>,
        out: ShortArray,
    ) {
        require(out.size == AudioFormat.SAMPLES_PER_FRAME) { "out holds ${out.size} samples" }
        sums.fill(0)
        for ((senderId, voice) in voices) {
            require(voice.size == AudioFormat.SAMPLES_PER_FRAME) { "voice $senderId holds ${voice.size} samples" }
            if (senderId == ownSenderId) continue
            for (i in sums.indices) sums[i] += voice[i]
        }
        for (i in sums.indices) {
            out[i] = sums[i].coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }
}
