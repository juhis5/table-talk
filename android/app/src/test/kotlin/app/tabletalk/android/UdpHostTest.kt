package app.tabletalk.android

import app.tabletalk.transport.Datagram
import app.tabletalk.transport.GuestLink
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

private const val TIMEOUT_MS = 5_000L

class UdpHostTest {
    @Volatile
    private var nowMs = 0L
    private val host = UdpHost(clockMs = { nowMs }, sweepMs = 10)
    private val hostPort = host.open(InetAddress.getLoopbackAddress())
    private val sockets = mutableListOf<DatagramSocket>()

    @AfterTest
    fun closeSockets() {
        host.close()
        sockets.forEach { it.close() }
    }

    @Test
    fun carriesAPacketEachWayOverLocalhost() {
        val guest = guest()

        guest.say(byteArrayOf(1, 2, 3))
        val datagram = nextDatagram()
        host.send(datagram.from, byteArrayOf(4, 5))

        assertContentEquals(byteArrayOf(1, 2, 3), datagram.bytes)
        assertContentEquals(byteArrayOf(4, 5), guest.hear())
    }

    @Test
    fun givesEveryAddressItsOwnLinkAndKeepsIt() {
        val first = guest()
        val second = guest()

        first.say(byteArrayOf(1))
        second.say(byteArrayOf(2))
        first.say(byteArrayOf(3))
        val links = nextDatagrams(3).map { it.from }

        assertNotEquals(links[0], links[1])
        assertEquals(links[0], links[2])
        assertEquals(setOf(links[0], links[1]), host.guests.value)
    }

    @Test
    fun dropsAGuestSilentForFiveSecondsAndGivesItANewLinkWhenItReturns() {
        val guest = guest()
        guest.say(byteArrayOf(1))
        val gone = nextDatagram().from

        nowMs = 5_000
        awaitGuests { it.isEmpty() }
        host.send(gone, byteArrayOf(8))
        guest.say(byteArrayOf(2))
        val back = nextDatagram().from
        host.send(back, byteArrayOf(9))

        assertNotEquals(gone, back)
        assertContentEquals(byteArrayOf(9), guest.hear())
    }

    @Test
    fun dropsADatagramTooBigToBeAPacket() {
        val guest = guest()

        guest.say(ByteArray(1_401))
        guest.say(ByteArray(1_400))

        assertEquals(1_400, nextDatagram().bytes.size)
    }

    @Test
    fun keepsOnlyTheNewestDatagramsWhenNobodyReadsThem() {
        val guest = guest()

        repeat(100) { guest.say(byteArrayOf(it.toByte())) }
        guest().say(byteArrayOf(100))
        awaitGuests { it.size == 2 }
        // The host drops silent guests only after it has stored the datagram it just received.
        nowMs = 5_000
        awaitGuests { it.isEmpty() }
        host.close()
        val kept = runBlocking { withTimeout(TIMEOUT_MS) { host.received.toList() } }

        assertEquals((37..100).toList(), kept.map { it.bytes.single().toInt() })
    }

    @Test
    fun closingEndsReceivedAndRemovesEveryGuest() {
        guest().say(byteArrayOf(1))
        nextDatagram()

        host.close()
        host.close()

        runBlocking { withTimeout(TIMEOUT_MS) { host.received.collect() } }
        assertEquals(emptySet(), host.guests.value)
    }

    private fun awaitGuests(isReached: (Set<GuestLink>) -> Boolean) {
        runBlocking { withTimeout(TIMEOUT_MS) { host.guests.first { isReached(it) } } }
    }

    private fun nextDatagrams(count: Int): List<Datagram> {
        val datagrams = host.received.take(count)
        return runBlocking { withTimeout(TIMEOUT_MS) { datagrams.toList() } }
    }

    private fun guest() = DatagramSocket().also { sockets += it }.apply { soTimeout = TIMEOUT_MS.toInt() }

    private fun DatagramSocket.say(bytes: ByteArray) {
        send(DatagramPacket(bytes, bytes.size, InetSocketAddress(InetAddress.getLoopbackAddress(), hostPort)))
    }

    private fun DatagramSocket.hear(): ByteArray {
        val packet = DatagramPacket(ByteArray(2_000), 2_000)
        receive(packet)
        return packet.data.copyOf(packet.length)
    }

    private fun nextDatagram(): Datagram = runBlocking { withTimeout(TIMEOUT_MS) { host.received.first() } }
}
