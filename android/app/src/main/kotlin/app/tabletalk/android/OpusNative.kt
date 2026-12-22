package app.tabletalk.android

/** The libopus calls in `opus_jni.cpp`. */
internal object OpusNative {
    init {
        System.loadLibrary("tabletalk")
    }

    external fun createEncoder(
        sampleRateHz: Int,
        channels: Int,
        bitrateBps: Int,
        expectedLossPercent: Int,
    ): Long

    external fun destroyEncoder(handle: Long)

    external fun encode(
        handle: Long,
        pcm: ShortArray,
    ): ByteArray?

    external fun createDecoder(
        sampleRateHz: Int,
        channels: Int,
    ): Long

    external fun destroyDecoder(handle: Long)

    /** Fills [pcm] from [frame]. Like the two below, returns false and leaves [pcm] alone if it can't. */
    external fun decode(
        handle: Long,
        frame: ByteArray,
        pcm: ShortArray,
    ): Boolean

    /** Fills [pcm] with the frame before [nextFrame], from its forward error correction data. */
    external fun recover(
        handle: Long,
        nextFrame: ByteArray,
        pcm: ShortArray,
    ): Boolean

    /** Fills [pcm] with audio standing in for a missing frame. */
    external fun conceal(
        handle: Long,
        pcm: ShortArray,
    ): Boolean
}
