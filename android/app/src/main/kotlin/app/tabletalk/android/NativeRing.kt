package app.tabletalk.android

/** The calls in `ring_jni.cpp`. */
internal object RingNative {
    init {
        NativeLibrary.load()
    }

    external fun create(capacitySamples: Int): Long

    external fun destroy(handle: Long)

    external fun write(
        handle: Long,
        pcm: ShortArray,
    ): Boolean

    external fun read(
        handle: Long,
        pcm: ShortArray,
    ): Boolean

    external fun buffered(handle: Long): Int

    external fun clear(handle: Long)
}

/**
 * A ring of PCM samples in native memory, shared with an audio callback. One thread at a time may
 * call it while a callback works the other end. [close] only after that callback has stopped.
 */
internal class NativeRing(
    capacitySamples: Int,
) : AutoCloseable {
    private var pointer: Long

    init {
        require(capacitySamples > 0 && capacitySamples.countOneBits() == 1) {
            "The capacity must be a power of two, got $capacitySamples"
        }
        pointer = RingNative.create(capacitySamples)
    }

    val handle: Long
        get() {
            check(pointer != 0L) { "The ring is closed" }
            return pointer
        }

    val bufferedSamples: Int get() = RingNative.buffered(handle)

    /** Writes all of [pcm], or nothing and returns false when there is no room. */
    fun write(pcm: ShortArray): Boolean = RingNative.write(handle, pcm)

    /** Fills all of [pcm], or leaves it untouched and returns false when too little is buffered. */
    fun read(pcm: ShortArray): Boolean = RingNative.read(handle, pcm)

    /** Drops what is buffered. */
    fun clear() = RingNative.clear(handle)

    override fun close() {
        if (pointer == 0L) return
        RingNative.destroy(pointer)
        pointer = 0L
    }
}
