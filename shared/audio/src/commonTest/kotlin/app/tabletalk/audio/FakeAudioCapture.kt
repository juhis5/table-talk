package app.tabletalk.audio

class FakeAudioCapture : AudioCapture {
    private val buffered = ArrayDeque<Short>()
    var started = false
        private set

    /** Plays the part of the real-time callback: adds microphone samples to the ring. */
    fun feed(samples: ShortArray) {
        buffered.addAll(samples.toList())
    }

    override fun start() {
        started = true
    }

    override fun stop() {
        started = false
    }

    override fun read(frame: ShortArray): Boolean {
        if (buffered.size < AudioFormat.SAMPLES_PER_FRAME) return false
        for (i in 0 until AudioFormat.SAMPLES_PER_FRAME) frame[i] = buffered.removeFirst()
        return true
    }
}
