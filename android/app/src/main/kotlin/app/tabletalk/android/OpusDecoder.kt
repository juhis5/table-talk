package app.tabletalk.android

import app.tabletalk.audio.AudioFormat
import app.tabletalk.audio.FrameDecoder

/**
 * [FrameDecoder] on libopus. A frame it can't decode, such as a corrupt one from the network, is
 * concealed like a missing one.
 *
 * Not thread-safe: call [decode], [conceal] and [close] from one thread at a time.
 */
class OpusDecoder : FrameDecoder {
    private val handle =
        OpusHandle(
            OpusNative.createDecoder(AudioFormat.SAMPLE_RATE_HZ, AudioFormat.CHANNELS),
            OpusNative::destroyDecoder,
        )

    override fun decode(
        frame: ByteArray,
        pcm: ShortArray,
    ) {
        requireOneFrame(pcm)
        if (!OpusNative.decode(handle.get(), frame, pcm)) conceal(pcm)
    }

    override fun conceal(
        pcm: ShortArray,
        nextFrame: ByteArray?,
    ) {
        requireOneFrame(pcm)
        if (nextFrame != null && OpusNative.recover(handle.get(), nextFrame, pcm)) return
        check(OpusNative.conceal(handle.get(), pcm)) { "libopus could not conceal a frame" }
    }

    override fun close() = handle.close()
}
