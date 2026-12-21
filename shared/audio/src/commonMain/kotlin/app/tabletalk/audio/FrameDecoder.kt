package app.tabletalk.audio

/**
 * Turns one sender's encoded frames back into PCM. One per sender, because Opus decoder state
 * follows a single stream. The adapter wraps libopus (48 kHz, mono, 10 ms, ADR 0014). Holds native
 * state until [close].
 */
interface FrameDecoder : AutoCloseable {
    /** Fills [pcm] with one **Frame** of PCM decoded from [frame]. */
    fun decode(
        frame: ByteArray,
        pcm: ShortArray,
    )

    /**
     * Fills [pcm] with one **Frame** standing in for a missing one. When [nextFrame], the frame
     * that follows the gap, is given, its forward error correction data is used to recover it.
     */
    fun conceal(
        pcm: ShortArray,
        nextFrame: ByteArray? = null,
    )
}
