package app.tabletalk.audio

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.refTo
import kotlinx.cinterop.value
import opus.opus_decode
import opus.opus_decoder_create
import opus.opus_decoder_destroy

/** [FrameDecoder] over libopus. Not thread-safe. */
@OptIn(ExperimentalForeignApi::class)
class OpusDecoder : FrameDecoder {
    private val decoder =
        memScoped {
            val error = alloc<IntVar>()
            val created = opus_decoder_create(AudioFormat.SAMPLE_RATE_HZ, AudioFormat.CHANNELS, error.ptr)
            checkOpus(error.value)
            checkNotNull(created)
        }
    private var isClosed = false

    /** A [frame] that isn't 10 ms of Opus, which any phone on the network can send, is concealed. */
    override fun decode(
        frame: ByteArray,
        pcm: ShortArray,
    ) {
        if (!decodes(frame, pcm, useErrorCorrection = 0)) conceal(pcm)
    }

    override fun conceal(
        pcm: ShortArray,
        nextFrame: ByteArray?,
    ) {
        if (nextFrame != null && decodes(nextFrame, pcm, useErrorCorrection = 1)) return
        // Opus fills in for a loss when it gets no frame.
        checkOpus(opusDecode(frame = null, pcm, useErrorCorrection = 0))
    }

    private fun decodes(
        frame: ByteArray,
        pcm: ShortArray,
        useErrorCorrection: Int,
    ) = frame.isNotEmpty() && opusDecode(frame, pcm, useErrorCorrection) == pcm.size

    private fun opusDecode(
        frame: ByteArray?,
        pcm: ShortArray,
        useErrorCorrection: Int,
    ): Int {
        check(!isClosed) { "decode after close" }
        require(pcm.size == AudioFormat.SAMPLES_PER_FRAME) { "pcm holds ${pcm.size} samples" }
        val frameBytes = frame?.asUByteArray()?.refTo(0)
        return opus_decode(decoder, frameBytes, frame?.size ?: 0, pcm.refTo(0), pcm.size, useErrorCorrection)
    }

    override fun close() {
        if (isClosed) return
        isClosed = true
        opus_decoder_destroy(decoder)
    }
}
