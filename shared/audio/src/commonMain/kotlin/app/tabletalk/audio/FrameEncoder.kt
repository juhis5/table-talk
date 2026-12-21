package app.tabletalk.audio

/**
 * Encodes this phone's voice into **Frames**. One per phone. The adapter wraps libopus with the
 * README "Audio stack" settings ([AudioFormat], about 24 kbps) and in-band forward error correction
 * on, so a [FrameDecoder] can recover a lost frame from the next one. Holds native state until
 * [close].
 */
interface FrameEncoder : AutoCloseable {
    /** Encodes [AudioFormat.SAMPLES_PER_FRAME] samples of [pcm] into one **Frame**. */
    fun encode(pcm: ShortArray): ByteArray
}
