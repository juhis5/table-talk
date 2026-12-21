package app.tabletalk.audio

/**
 * Microphone input. The platform's real-time callback writes 16-bit PCM into a ring buffer and
 * never runs Kotlin (ADR 0014); Kotlin reads from the ring on a normal thread.
 */
interface AudioCapture {
    fun start()

    fun stop()

    /**
     * Fills [frame] with exactly one **Frame** of PCM, [AudioFormat.SAMPLES_PER_FRAME] samples, and
     * returns true. Returns false and leaves [frame] untouched when fewer samples are buffered.
     */
    fun read(frame: ShortArray): Boolean
}
