package app.tabletalk.audio

class FakeAudioPlayout(
    private val capacityFrames: Int,
) : AudioPlayout {
    private val ring = ArrayDeque<ShortArray>()
    private val _written = mutableListOf<ShortArray>()
    var started = false
        private set

    /** Every frame accepted so far, in order. */
    val written: List<ShortArray> get() = _written

    override val bufferedSamples: Int get() = ring.size * AudioFormat.SAMPLES_PER_FRAME

    override fun start() {
        started = true
    }

    override fun stop() {
        started = false
    }

    override fun write(frame: ShortArray): Boolean {
        if (ring.size >= capacityFrames) return false
        ring.addLast(frame.copyOf())
        _written.add(frame.copyOf())
        return true
    }

    /** Plays the part of the real-time output callback: takes one frame out of the ring. */
    fun playOneFrame() {
        ring.removeFirst()
    }
}
