package app.tabletalk.audio

class FakeAudioOutput(
    private val capacityBlocks: Int,
) : AudioOutput {
    private val ring = ArrayDeque<ShortArray>()
    private val _written = mutableListOf<ShortArray>()

    /** Every block of samples accepted so far, in order. */
    val written: List<ShortArray> get() = _written

    override val bufferedSamples: Int get() = ring.size * AudioFormat.SAMPLES_PER_FRAME

    override fun start() = Unit

    override fun stop() = ring.clear()

    override fun write(pcm: ShortArray): Boolean {
        if (ring.size >= capacityBlocks) return false
        ring.addLast(pcm.copyOf(AudioFormat.SAMPLES_PER_FRAME))
        _written.add(pcm.copyOf(AudioFormat.SAMPLES_PER_FRAME))
        return true
    }

    /** Plays the part of the real-time output callback: takes one block out of the ring. */
    fun playOneBlock() {
        ring.removeFirst()
    }
}
