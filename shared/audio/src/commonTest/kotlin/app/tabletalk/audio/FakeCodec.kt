package app.tabletalk.audio

/** Lossless stand-in for Opus: the "encoded" frame is the PCM as little-endian bytes. */
class FakeFrameEncoder : FrameEncoder {
    override fun encode(pcm: ShortArray): ByteArray {
        val bytes = ByteArray(pcm.size * 2)
        pcm.forEachIndexed { i, s ->
            bytes[2 * i] = s.toByte()
            bytes[2 * i + 1] = (s.toInt() shr 8).toByte()
        }
        return bytes
    }

    override fun close() = Unit
}

class FakeFrameDecoder : FrameDecoder {
    override fun decode(
        frame: ByteArray,
        pcm: ShortArray,
    ) {
        for (i in pcm.indices) {
            pcm[i] = ((frame[2 * i].toInt() and 0xFF) or (frame[2 * i + 1].toInt() shl 8)).toShort()
        }
    }

    override fun conceal(
        pcm: ShortArray,
        nextFrame: ByteArray?,
    ) {
        if (nextFrame != null) decode(nextFrame, pcm) else pcm.fill(0)
    }

    override fun close() = Unit
}
