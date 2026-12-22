package app.tabletalk.android

import app.tabletalk.audio.AudioFormat
import app.tabletalk.audio.FrameEncoder
import app.tabletalk.audio.OpusSettings

/**
 * [FrameEncoder] on libopus: voice, set up by [OpusSettings], in-band forward error correction on.
 *
 * Not thread-safe: call [encode] and [close] from one thread at a time.
 */
class OpusEncoder : FrameEncoder {
    private val handle =
        OpusHandle(
            OpusNative.createEncoder(
                AudioFormat.SAMPLE_RATE_HZ,
                AudioFormat.CHANNELS,
                OpusSettings.BITRATE_BPS,
                OpusSettings.EXPECTED_LOSS_PERCENT,
            ),
            OpusNative::destroyEncoder,
        )

    override fun encode(pcm: ShortArray): ByteArray {
        requireOneFrame(pcm)
        return checkNotNull(OpusNative.encode(handle.get(), pcm)) { "libopus could not encode the frame" }
    }

    override fun close() = handle.close()
}
