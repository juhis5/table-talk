package app.tabletalk.android

/**
 * What the real-time callbacks do with a ring, which production Kotlin never does. Its bindings
 * (`ring_callback_host_jni.cpp`) are compiled into the host build of libtabletalk only.
 */
internal object RingCallbackSide {
    /** The input callback: keeps what fits. */
    external fun capture(
        ring: Long,
        pcm: ShortArray,
    )

    /** The output callback: fills all of [pcm], with silence where the ring runs out. */
    external fun play(
        ring: Long,
        pcm: ShortArray,
    )
}
