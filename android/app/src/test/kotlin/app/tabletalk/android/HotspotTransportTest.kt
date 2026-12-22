package app.tabletalk.android

import app.tabletalk.transport.Invite
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

private const val TIMEOUT_MS = 5_000L

private class FakeLease : HotspotLease {
    override val credentials = HotspotCredentials("AndroidShare_1234", "correct horse")
    var isClosed = false

    override fun close() {
        isClosed = true
    }
}

private class FakeHotspot(
    private val onStart: FakeHotspot.() -> Unit = {},
) : Hotspot {
    val lease = FakeLease()
    lateinit var listener: HotspotListener
    var isStarted = false

    override fun start(listener: HotspotListener) {
        this.listener = listener
        isStarted = true
        onStart()
    }

    fun succeed() = listener.onStarted(lease)
}

/** Has the hotspot's address from look number [appearsAt] on: the first look is before it starts. */
private class FakeAddresses(
    private val appearsAt: Int,
) : HostAddresses {
    private var looks = 0
    var isClosed = false

    override fun current(): Set<InetAddress> {
        looks++
        return if (looks < appearsAt) emptySet() else setOf(InetAddress.getByName("192.168.43.1"))
    }

    override fun close() {
        isClosed = true
    }
}

class HotspotTransportTest {
    private val transports = mutableListOf<HotspotTransport>()
    private var listenedOn: String? = null
    private var whileListening = {}

    @AfterTest
    fun closeTransports() = transports.forEach { it.close() }

    @Test
    fun invitesGuestsToTheHotspotAndThePortItListensOn() =
        runBlocking {
            val hotspot = FakeHotspot { succeed() }
            val transport = transport(hotspot)

            val invite = transport.open() as Invite.Hotspot

            assertEquals(Invite.Hotspot("AndroidShare_1234", "correct horse", "192.168.43.1", invite.port), invite)
            assertEquals(invite.hostAddress, listenedOn)
            DatagramSocket().use { guest ->
                val to = InetSocketAddress(InetAddress.getLoopbackAddress(), invite.port)
                guest.send(DatagramPacket(byteArrayOf(7), 1, to))
                assertContentEquals(byteArrayOf(7), withTimeout(TIMEOUT_MS) { transport.received.first() }.bytes)
            }
        }

    @Test
    fun failsToOpenWithTheHotspotsReason() =
        runBlocking {
            val transport = transport(FakeHotspot { listener.onFailed("No free Wi-Fi channel") })

            val failure = assertFailsWith<IOException> { transport.open() }

            assertEquals("No free Wi-Fi channel", failure.message)
        }

    @Test
    fun releasesTheHotspotWhenNoNewAddressAppears() =
        runBlocking {
            val hotspot = FakeHotspot { succeed() }
            val transport = transport(hotspot, FakeAddresses(appearsAt = Int.MAX_VALUE))

            val failure = assertFailsWith<IOException> { transport.open() }

            assertEquals("The hotspot started but has no network address", failure.message)
            assertTrue(hotspot.lease.isClosed)
        }

    @Test
    fun releasesAHotspotThatStartsAfterOpenWasCancelled() =
        runBlocking {
            val hotspot = FakeHotspot()
            val transport = transport(hotspot)
            val opening = async { transport.open() }
            yield()

            opening.cancel()
            opening.join()
            hotspot.succeed()

            assertTrue(hotspot.lease.isClosed)
        }

    @Test
    fun endsReceivedAndReleasesTheHotspotWhenItStops() =
        runBlocking {
            val hotspot = FakeHotspot { succeed() }
            val transport = transport(hotspot)
            transport.open()

            hotspot.listener.onStopped()

            withTimeout(TIMEOUT_MS) { transport.received.collect() }
            assertTrue(hotspot.lease.isClosed)
        }

    @Test
    fun endsReceivedWhenTetheringTakesTheRunningHotspot() =
        runBlocking {
            val hotspot = FakeHotspot { succeed() }
            val transport = transport(hotspot)
            transport.open()

            hotspot.listener.onFailed("Tethering started")

            withTimeout(TIMEOUT_MS) { transport.received.collect() }
            assertTrue(hotspot.lease.isClosed)
        }

    @Test
    fun failsToOpenWhenTheHotspotStopsWhileTheSocketOpens() =
        runBlocking {
            val hotspot = FakeHotspot { succeed() }
            whileListening = { hotspot.listener.onStopped() }

            val failure = assertFailsWith<IOException> { transport(hotspot).open() }

            assertEquals("The hotspot stopped", failure.message)
        }

    @Test
    fun failsToOpenWithTheReasonWhenTheHotspotStopsBeforeItHasAnAddress() =
        runBlocking {
            val hotspot =
                FakeHotspot {
                    succeed()
                    listener.onStopped()
                }

            val failure =
                assertFailsWith<IOException> { transport(hotspot, FakeAddresses(appearsAt = Int.MAX_VALUE)).open() }

            assertEquals("The hotspot stopped", failure.message)
        }

    @Test
    fun hostsOnAnAddressThePhoneHadBeforeTheHotspotStarted() =
        runBlocking {
            val addresses = FakeAddresses(appearsAt = 1)
            val transport = transport(FakeHotspot { succeed() }, addresses)

            assertEquals("192.168.43.1", (transport.open() as Invite.Hotspot).hostAddress)
            assertTrue(addresses.isClosed)
        }

    @Test
    fun staysClosedWhenClosedBeforeOpening() =
        runBlocking {
            val hotspot = FakeHotspot()
            val transport = transport(hotspot)

            transport.close()
            transport.close()

            assertFailsWith<IOException> { transport.open() }
            assertEquals(false, hotspot.isStarted)
        }

    private fun transport(
        hotspot: Hotspot,
        addresses: HostAddresses = FakeAddresses(appearsAt = 3),
    ): HotspotTransport {
        val udp = UdpHost({ 0L }, sweepMs = 10)
        // The hotspot's address doesn't exist on the test machine, so the socket listens on loopback.
        val listenOn = { address: InetAddress ->
            listenedOn = address.hostAddress
            udp.open(InetAddress.getLoopbackAddress()).also { whileListening() }
        }
        return HotspotTransport(hotspot, { addresses }, udp, pollMs = 1, listenOn).also { transports += it }
    }
}
