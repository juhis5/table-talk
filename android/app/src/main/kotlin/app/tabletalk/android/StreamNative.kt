package app.tabletalk.android

/** The Oboe stream calls in `voice_stream_jni.cpp`. Only a phone's build of libtabletalk has them. */
internal object StreamNative {
    init {
        NativeLibrary.load()
    }

    external fun create(
        ring: Long,
        isInput: Boolean,
        withSession: Boolean,
    ): Long

    /** Returns null once the stream is running, else why it could not start. */
    external fun start(handle: Long): String?

    external fun stop(handle: Long)

    external fun reopenIfLost(handle: Long)

    external fun sessionId(handle: Long): Int

    external fun destroy(handle: Long)
}
