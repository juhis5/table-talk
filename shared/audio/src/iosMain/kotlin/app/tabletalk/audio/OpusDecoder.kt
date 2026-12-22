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
import opus.opus_packet_get_nb_samples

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
        if (!decodes(frame, pcm, fromErrorCorrection = false)) conceal(pcm)
    }

    override fun conceal(
        pcm: ShortArray,
        nextFrame: ByteArray?,
    ) {
        if (nextFrame != null && decodes(nextFrame, pcm, fromErrorCorrection = true)) return
        // Opus fills in for a loss when it gets no frame.
        checkOpus(opusDecode(frame = null, pcm, fromErrorCorrection = false))
    }

    private fun decodes(
        frame: ByteArray,
        pcm: ShortArray,
        fromErrorCorrection: Boolean,
    ) = isOneFrameLong(frame) && opusDecode(frame, pcm, fromErrorCorrection) == pcm.size

    // Checked before decoding, so a frame of another length can't disturb the decoder's state.
    private fun isOneFrameLong(frame: ByteArray): Boolean {
        if (frame.isEmpty()) return false
        val samples = opus_packet_get_nb_samples(frame.asUByteArray().refTo(0), frame.size, AudioFormat.SAMPLE_RATE_HZ)
        return samples == AudioFormat.SAMPLES_PER_FRAME
    }

    private fun opusDecode(
        frame: ByteArray?,
        pcm: ShortArray,
        fromErrorCorrection: Boolean,
    ): Int {
        check(!isClosed) { "decode after close" }
        require(pcm.size == AudioFormat.SAMPLES_PER_FRAME) { "pcm holds ${pcm.size} samples" }
        val frameBytes = frame?.asUByteArray()?.refTo(0)
        val decodeFec = if (fromErrorCorrection) 1 else 0
        return opus_decode(decoder, frameBytes, frame?.size ?: 0, pcm.refTo(0), pcm.size, decodeFec)
    }

    override fun close() {
        if (isClosed) return
        isClosed = true
        opus_decoder_destroy(decoder)
    }
}
