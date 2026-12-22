package app.tabletalk.audio

/** The encoder settings both platforms' Opus adapters use, next to [AudioFormat] and in-band FEC on. */
object OpusSettings {
    /** README "Audio stack". */
    const val BITRATE_BPS = 24_000

    /**
     * The loss the encoder plans for, a guess until the first device measurements. libopus 1.6.1
     * weighs it against the bitrate: at 24 kbps, 5 % adds no error correction data, while 10 %
     * adds it and narrows the audio from fullband to wideband.
     */
    const val EXPECTED_LOSS_PERCENT = 10
}
