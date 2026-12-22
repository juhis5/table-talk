package app.tabletalk.session

import app.tabletalk.protocol.Packet
import app.tabletalk.protocol.PacketHeader
import app.tabletalk.transport.Datagram
import app.tabletalk.transport.GuestLink
import app.tabletalk.transport.HostTransport
import app.tabletalk.transport.Invite
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

private class RecordingHostTransport : HostTransport {
    val sent = mutableListOf<Pair<GuestLink, ByteArray>>()

    override suspend fun open(): Invite = error("not used by the relay")

    override val guests: StateFlow<Set<GuestLink>> get() = error("not used by the relay")
    override val received: Flow<Datagram> get() = error("not used by the relay")

    override fun send(
        to: GuestLink,
        bytes: ByteArray,
    ) {
        sent += to to bytes
    }

    override fun close() = Unit
}

class RelayTest {
    private val transport = RecordingHostTransport()
    private val relay = Relay(transport)
    private val linkA = GuestLink(1)
    private val linkB = GuestLink(2)
    private val linkC = GuestLink(3)

    private fun packetFrom(senderId: Int): ByteArray =
        Packet(
            PacketHeader(senderId = senderId, sequenceNumber = 7, timestampSamples = 960),
            byteArrayOf(5, 6, 7),
        ).encode()

    private fun seatThree() {
        relay.seat(senderId = 1, link = linkA)
        relay.seat(senderId = 2, link = linkB)
        relay.seat(senderId = 3, link = linkC)
    }

    @Test
    fun `relays the received bytes unchanged`() {
        seatThree()
        val bytes = packetFrom(senderId = 1)
        val expected = bytes.copyOf()

        relay.relay(Datagram(linkA, bytes))

        assertEquals(2, transport.sent.size)
        transport.sent.forEach { (_, sent) -> assertContentEquals(expected, sent) }
    }

    @Test
    fun `sends to every other seated guest`() {
        seatThree()

        relay.relay(Datagram(linkA, packetFrom(senderId = 1)))

        assertEquals(setOf(linkB, linkC), transport.sent.map { it.first }.toSet())
        assertEquals(2, transport.sent.size)
    }

    @Test
    fun `never sends a packet back to its sender`() {
        seatThree()

        relay.relay(Datagram(linkB, packetFrom(senderId = 2)))

        assertEquals(setOf(linkA, linkC), transport.sent.map { it.first }.toSet())
    }

    @Test
    fun `drops a packet from a sender id that is not seated or was unseated`() {
        seatThree()
        relay.unseat(linkA)

        relay.relay(Datagram(linkA, packetFrom(senderId = 9)))
        relay.relay(Datagram(linkA, packetFrom(senderId = 1)))

        assertTrue(transport.sent.isEmpty())
    }

    @Test
    fun `drops a packet whose sender id is seated on a different link`() {
        seatThree()

        relay.relay(Datagram(linkB, packetFrom(senderId = 1)))

        assertTrue(transport.sent.isEmpty())
    }

    @Test
    fun `drops bytes that do not decode`() {
        seatThree()

        relay.relay(Datagram(linkA, byteArrayOf(1, 0)))
        relay.relay(Datagram(linkA, packetFrom(senderId = 1).also { it[0] = 2 }))

        assertTrue(transport.sent.isEmpty())
    }

    @Test
    fun `stops sending to a guest once unseated`() {
        seatThree()
        relay.unseat(linkC)

        relay.relay(Datagram(linkA, packetFrom(senderId = 1)))

        assertEquals(listOf(linkB), transport.sent.map { it.first })
    }

    @Test
    fun `unseating a guest that left keeps the newer guest given its id`() {
        seatThree()
        val linkD = GuestLink(4)
        relay.seat(senderId = 3, link = linkD)
        relay.unseat(linkC)

        relay.relay(Datagram(linkA, packetFrom(senderId = 1)))

        assertEquals(setOf(linkB, linkD), transport.sent.map { it.first }.toSet())
    }

    @Test
    fun `seating a link again replaces its earlier sender id`() {
        seatThree()
        relay.seat(senderId = 4, link = linkC)

        relay.relay(Datagram(linkC, packetFrom(senderId = 3)))
        relay.relay(Datagram(linkA, packetFrom(senderId = 1)))

        assertEquals(listOf(linkB, linkC), transport.sent.map { it.first }.sortedBy { it.id })
    }

    @Test
    fun `refuses a sender id outside the protocol range`() {
        assertFailsWith<IllegalArgumentException> { relay.seat(senderId = -1, link = linkA) }
        assertFailsWith<IllegalArgumentException> { relay.seat(senderId = 256, link = linkA) }
        relay.seat(senderId = 0, link = linkA)
        relay.seat(senderId = 255, link = linkB)
    }
}
