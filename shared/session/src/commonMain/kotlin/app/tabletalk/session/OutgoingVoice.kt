package app.tabletalk.session

import app.tabletalk.audio.AudioFormat
import app.tabletalk.protocol.Packet
import app.tabletalk.protocol.PacketHeader

private const val SEQUENCE_MASK = 0xFFFF
private const val TIMESTAMP_MASK = 0xFFFFFFFFL

/** This phone's voice on its way out: captured frames, encoded and numbered as packets. */
internal class OutgoingVoice(
    private val senderId: Int,
    private val audio: SessionAudio,
) {
    private val pcm = ShortArray(AudioFormat.SAMPLES_PER_FRAME)
    private var sequence = 0
    private var timestampSamples = 0L

    /** Gives [transmit] one packet per frame the microphone has ready, so capture can't back up. */
    fun send(transmit: (ByteArray) -> Unit) {
        while (audio.capture.read(pcm)) {
            val header = PacketHeader(senderId, sequence, timestampSamples)
            transmit(Packet(header, audio.encoder.encode(pcm)).encode())
            sequence = (sequence + 1) and SEQUENCE_MASK
            timestampSamples = (timestampSamples + AudioFormat.SAMPLES_PER_FRAME) and TIMESTAMP_MASK
        }
    }
}
