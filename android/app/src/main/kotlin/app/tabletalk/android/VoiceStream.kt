package app.tabletalk.android

/**
 * One Oboe stream and its ring, running between [start] and [stop]. Any thread may call it, but
 * [read] and [write] serve one audio-processing thread.
 */
internal class VoiceStream(
    isInput: Boolean,
    capacitySamples: Int,
    withSession: Boolean,
) : AutoCloseable {
    private val ring = NativeRing(capacitySamples)
    private var handle = StreamNative.create(ring.handle, isInput, withSession)
    private val name = if (isInput) "microphone" else "audio output"

    // Guards the ring. Opening and closing a stream takes long, so it only holds the object's own
    // lock, and read and write never wait for it.
    private val ringLock = Any()

    @Volatile
    var isStarted = false
        private set

    val sessionId: Int
        @Synchronized get() = if (handle == 0L) NO_SESSION else StreamNative.sessionId(handle)

    val bufferedSamples: Int
        get() = synchronized(ringLock) { if (isStarted) ring.bufferedSamples else 0 }

    @Synchronized
    fun start() {
        check(handle != 0L) { "The audio is closed" }
        if (isStarted) return
        val failure = StreamNative.start(handle)
        check(failure == null) { "Could not open the $name: $failure" }
        isStarted = true
    }

    /** Closes the stream first, so the callback is gone when the ring is emptied. */
    @Synchronized
    fun stop() {
        if (!isStarted) return
        StreamNative.stop(handle)
        synchronized(ringLock) {
            ring.clear()
            isStarted = false
        }
    }

    fun read(pcm: ShortArray): Boolean = synchronized(ringLock) { isStarted && ring.read(pcm) }

    fun write(pcm: ShortArray): Boolean = synchronized(ringLock) { isStarted && ring.write(pcm) }

    @Synchronized
    fun reopenIfLost() {
        if (isStarted) StreamNative.reopenIfLost(handle)
    }

    @Synchronized
    override fun close() {
        if (handle == 0L) return
        stop()
        StreamNative.destroy(handle)
        handle = 0L
        synchronized(ringLock) { ring.close() }
    }

    companion object {
        const val NO_SESSION = -1
    }
}
