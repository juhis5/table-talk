package app.tabletalk.session

import app.tabletalk.audio.AudioFormat
import app.tabletalk.audio.Mixer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// Often enough to watch on the debug overlay, without rebuilding the list on every frame.
private const val FRAMES_PER_STATS = 250 / AudioFormat.FRAME_MILLIS

/** Both directions of one phone's audio. [tick] does the work of one frame. Not thread-safe. */
internal class AudioPipeline(
    private val audio: SessionAudio,
) {
    private class Running(
        val outgoing: OutgoingVoice,
        val mixer: Mixer,
    )

    private var running: Running? = null
    private val mix = ShortArray(AudioFormat.SAMPLES_PER_FRAME)

    val incoming = IncomingVoices(audio.newDecoder)

    private val mutableStats = MutableStateFlow(LinkStats())
    private var framesSinceStats = 0

    /** [Session.stats] of the session that owns this pipeline. */
    val stats: StateFlow<LinkStats> = mutableStats.asStateFlow()

    /** Starts the microphone and speaker once this phone knows its sender id; later calls do nothing. */
    fun start(ownSenderId: Int) {
        if (running != null) return
        audio.capture.start()
        audio.output.start()
        running = Running(OutgoingVoice(ownSenderId, audio), Mixer(ownSenderId))
    }

    /** Sends what was captured through [transmit] and plays the next mix. Does nothing before [start]. */
    fun tick(transmit: (ByteArray) -> Unit) {
        val active = running ?: return
        active.outgoing.send(transmit)
        active.mixer.mix(incoming.nextFrames(), mix)
        audio.output.write(mix)
        publishStats()
    }

    private fun publishStats() {
        if (++framesSinceStats < FRAMES_PER_STATS) return
        framesSinceStats = 0
        mutableStats.value = incoming.stats(audio.output.bufferedSamples)
    }

    fun close() {
        mutableStats.value = LinkStats()
        releaseAll(audio.capture::stop, audio.output::stop, audio.encoder::close, incoming::close)
    }
}
