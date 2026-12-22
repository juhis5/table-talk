package app.tabletalk.audio

class FakeAudioCapture : AudioCapture {
    private val buffered = ArrayDeque<Short>()

    /** Plays the part of the real-time callback: adds microphone samples to the ring. */
    fun feed(samples: ShortArray) {
        buffered.addAll(samples.toList())
    }

    override fun start() = Unit

    override fun stop() = buffered.clear()

    override fun read(pcm: ShortArray): Boolean {
        if (buffered.size < AudioFormat.SAMPLES_PER_FRAME) return false
        for (i in 0 until AudioFormat.SAMPLES_PER_FRAME) pcm[i] = buffered.removeFirst()
        return true
    }
}
