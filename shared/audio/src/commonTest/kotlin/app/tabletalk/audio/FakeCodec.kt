package app.tabletalk.audio

/**
 * Lossless stand-in for Opus. A frame is this block's PCM followed by the previous block's PCM, both
 * as little-endian bytes, so the next frame can recover a lost one the way Opus in-band FEC does.
 */
class FakeFrameEncoder : FrameEncoder {
    private var previous = ShortArray(AudioFormat.SAMPLES_PER_FRAME)

    override fun encode(pcm: ShortArray): ByteArray {
        val bytes = ByteArray(FRAME_BYTES)
        writeBlock(pcm, bytes, offset = 0)
        writeBlock(previous, bytes, offset = BLOCK_BYTES)
        previous = pcm.copyOf(AudioFormat.SAMPLES_PER_FRAME)
        return bytes
    }

    override fun close() = Unit
}

class FakeFrameDecoder : FrameDecoder {
    override fun decode(
        frame: ByteArray,
        pcm: ShortArray,
    ) = readBlock(frame, pcm, offset = 0)

    override fun conceal(
        pcm: ShortArray,
        nextFrame: ByteArray?,
    ) {
        if (nextFrame != null) readBlock(nextFrame, pcm, offset = BLOCK_BYTES) else pcm.fill(0)
    }

    override fun close() = Unit
}

private const val BLOCK_BYTES = AudioFormat.SAMPLES_PER_FRAME * 2
private const val FRAME_BYTES = BLOCK_BYTES * 2

private fun writeBlock(
    pcm: ShortArray,
    bytes: ByteArray,
    offset: Int,
) {
    for (i in 0 until AudioFormat.SAMPLES_PER_FRAME) {
        bytes[offset + 2 * i] = pcm[i].toByte()
        bytes[offset + 2 * i + 1] = (pcm[i].toInt() shr 8).toByte()
    }
}

private fun readBlock(
    bytes: ByteArray,
    pcm: ShortArray,
    offset: Int,
) {
    for (i in 0 until AudioFormat.SAMPLES_PER_FRAME) {
        pcm[i] = ((bytes[offset + 2 * i].toInt() and 0xFF) or (bytes[offset + 2 * i + 1].toInt() shl 8)).toShort()
    }
}
