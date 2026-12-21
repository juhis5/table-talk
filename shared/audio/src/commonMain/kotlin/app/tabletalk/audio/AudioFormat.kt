package app.tabletalk.audio

/** The one audio format every **Frame** uses, from capture to **Playout** (ADR 0014). */
object AudioFormat {
    const val SAMPLE_RATE_HZ = 48_000
    const val CHANNELS = 1
    const val FRAME_MILLIS = 10
    const val SAMPLES_PER_FRAME = SAMPLE_RATE_HZ * FRAME_MILLIS / 1000
}
