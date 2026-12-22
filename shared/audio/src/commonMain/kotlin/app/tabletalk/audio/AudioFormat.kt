package app.tabletalk.audio

/**
 * The PCM format from the microphone to the speaker: 48 kHz mono, 16-bit, cut into 10 ms blocks
 * that each become one encoded **Frame** (README "Audio stack"; 48 kHz is also the packet
 * timestamp rate in docs/PROTOCOL.md).
 */
object AudioFormat {
    const val SAMPLE_RATE_HZ = 48_000
    const val CHANNELS = 1
    const val FRAME_MILLIS = 10

    /** The PCM samples in one **Frame**'s worth of audio: 480. */
    const val SAMPLES_PER_FRAME = SAMPLE_RATE_HZ * FRAME_MILLIS / 1000
}
