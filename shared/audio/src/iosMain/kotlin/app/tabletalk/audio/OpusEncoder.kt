package app.tabletalk.audio

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.refTo
import kotlinx.cinterop.value
import opus.OPUS_APPLICATION_VOIP
import opus.OPUS_SET_BITRATE_REQUEST
import opus.OPUS_SET_INBAND_FEC_REQUEST
import opus.OPUS_SET_PACKET_LOSS_PERC_REQUEST
import opus.OPUS_SET_SIGNAL_REQUEST
import opus.OPUS_SIGNAL_VOICE
import opus.opus_encode
import opus.opus_encoder_create
import opus.opus_encoder_ctl
import opus.opus_encoder_destroy

private const val BITRATE_BPS = 24_000

// Opus spends bits on forward error correction only when it expects loss. A guess until the first
// device measurements.
private const val EXPECTED_LOSS_PERCENT = 10

// The largest Opus packet for one frame (RFC 6716 §3.2.1: 1275 bytes plus the TOC byte).
private const val MAX_FRAME_BYTES = 1276

/** [FrameEncoder] over libopus. Not thread-safe. */
@OptIn(ExperimentalForeignApi::class)
class OpusEncoder : FrameEncoder {
    private val encoder =
        memScoped {
            val error = alloc<IntVar>()
            val created =
                opus_encoder_create(
                    AudioFormat.SAMPLE_RATE_HZ,
                    AudioFormat.CHANNELS,
                    OPUS_APPLICATION_VOIP,
                    error.ptr,
                )
            checkOpus(error.value)
            checkNotNull(created)
        }
    private val packet = ByteArray(MAX_FRAME_BYTES)
    private var isClosed = false

    init {
        set(OPUS_SET_BITRATE_REQUEST, BITRATE_BPS)
        set(OPUS_SET_SIGNAL_REQUEST, OPUS_SIGNAL_VOICE)
        set(OPUS_SET_INBAND_FEC_REQUEST, 1)
        set(OPUS_SET_PACKET_LOSS_PERC_REQUEST, EXPECTED_LOSS_PERCENT)
    }

    private fun set(
        request: Int,
        value: Int,
    ) = checkOpus(opus_encoder_ctl(encoder, request, value))

    override fun encode(pcm: ShortArray): ByteArray {
        check(!isClosed) { "encode after close" }
        require(pcm.size == AudioFormat.SAMPLES_PER_FRAME) { "pcm holds ${pcm.size} samples" }
        val packetBytes = packet.asUByteArray().refTo(0)
        val length = opus_encode(encoder, pcm.refTo(0), pcm.size, packetBytes, packet.size)
        checkOpus(length)
        return packet.copyOf(length)
    }

    override fun close() {
        if (isClosed) return
        isClosed = true
        opus_encoder_destroy(encoder)
    }
}
