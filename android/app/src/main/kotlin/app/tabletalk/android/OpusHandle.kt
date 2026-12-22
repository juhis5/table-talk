package app.tabletalk.android

import app.tabletalk.audio.AudioFormat

/** Owns one native codec, so it is destroyed once and never used afterwards. */
internal class OpusHandle(
    private var pointer: Long,
    private val destroy: (Long) -> Unit,
) : AutoCloseable {
    init {
        check(pointer != 0L) { "libopus could not create the codec" }
    }

    fun get(): Long {
        check(pointer != 0L) { "The codec is closed" }
        return pointer
    }

    override fun close() {
        if (pointer == 0L) return
        destroy(pointer)
        pointer = 0L
    }
}

internal fun requireOneFrame(pcm: ShortArray) =
    require(pcm.size == AudioFormat.SAMPLES_PER_FRAME) {
        "Expected ${AudioFormat.SAMPLES_PER_FRAME} samples, got ${pcm.size}"
    }
