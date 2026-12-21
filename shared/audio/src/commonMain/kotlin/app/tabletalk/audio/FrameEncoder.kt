package app.tabletalk.audio

/**
 * Turns one **Frame** of PCM into one encoded frame. One per phone. The adapter wraps libopus with
 * the settings ADR 0014 names (48 kHz, mono, 10 ms). Holds native state until [close].
 */
interface FrameEncoder : AutoCloseable {
    /** Encodes exactly [AudioFormat.SAMPLES_PER_FRAME] samples of [pcm]. */
    fun encode(pcm: ShortArray): ByteArray
}
