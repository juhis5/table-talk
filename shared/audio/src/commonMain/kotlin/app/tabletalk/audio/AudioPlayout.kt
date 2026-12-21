package app.tabletalk.audio

/**
 * Speaker output. Kotlin writes decoded **Frames** into a ring buffer that the platform's
 * real-time output callback reads; that callback never runs Kotlin (ADR 0014).
 */
interface AudioPlayout {
    fun start()

    fun stop()

    /** Samples written and not yet taken by the output callback, for latency stats. */
    val bufferedSamples: Int

    /**
     * Copies one **Frame** of PCM into the ring and returns true. Returns false and drops the
     * frame when the ring has no room for it.
     */
    fun write(frame: ShortArray): Boolean
}
