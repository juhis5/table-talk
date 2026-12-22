package app.tabletalk.session

import app.tabletalk.protocol.DecodeResult
import app.tabletalk.protocol.Packet
import app.tabletalk.protocol.PacketHeader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class OutgoingVoiceTest {
    private val phone = FakeAudio()
    private val voice = OutgoingVoice(senderId = 3, audio = phone.audio)
    private val sent = mutableListOf<PacketHeader>()

    private fun send() {
        voice.send { sent += assertIs<DecodeResult.Decoded>(Packet.decode(it)).packet.header }
    }

    @Test
    fun `sends every buffered frame with its sequence number and timestamp`() {
        phone.speak(level = 5, frames = 3)

        send()
        send()

        assertEquals(List(3) { PacketHeader(3, it, it * 480L) }, sent)
    }

    @Test
    fun `the sequence number wraps after 65535`() {
        phone.speak(level = 5, frames = 65_537)

        send()

        assertEquals(PacketHeader(3, 65_535, 65_535 * 480L), sent[65_535])
        assertEquals(PacketHeader(3, 0, 65_536 * 480L), sent[65_536])
    }
}
