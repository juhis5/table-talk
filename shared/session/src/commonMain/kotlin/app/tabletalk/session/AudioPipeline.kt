package app.tabletalk.session

import app.tabletalk.audio.AudioFormat
import app.tabletalk.audio.Mixer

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
    }

    fun close() {
        audio.capture.stop()
        audio.output.stop()
        audio.encoder.close()
        incoming.close()
    }
}
