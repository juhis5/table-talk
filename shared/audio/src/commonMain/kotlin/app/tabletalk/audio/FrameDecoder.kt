package app.tabletalk.audio

/**
 * Decodes one sender's **Frames** back into PCM. One per sender, because Opus decoder state follows
 * a single stream. The adapter wraps libopus with the [AudioFormat] settings. Holds native state
 * until [close].
 */
interface FrameDecoder : AutoCloseable {
    /** Fills [pcm] with the [AudioFormat.SAMPLES_PER_FRAME] samples decoded from [frame]. */
    fun decode(
        frame: ByteArray,
        pcm: ShortArray,
    )

    /**
     * Fills [pcm] with audio standing in for a missing **Frame**. When [nextFrame], the frame that
     * follows the gap, is given, its forward error correction data is used to recover the lost one.
     */
    fun conceal(
        pcm: ShortArray,
        nextFrame: ByteArray? = null,
    )
}
