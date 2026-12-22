package app.tabletalk.transport

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class FakeTransportTest {
    private val network = FakeTransportNetwork()
    private val host = network.host()

    @Test
    fun aGuestsBytesArriveAtTheHostTaggedWithThatGuest() =
        runTest {
            val invite = host.open()
            val a = network.guest()
            val b = network.guest()
            assertIs<ConnectResult.Connected>(a.connect(invite))
            assertIs<ConnectResult.Connected>(b.connect(invite))
            val (linkA, linkB) = host.guests.value.toList()

            b.send(byteArrayOf(2))
            val datagram = host.received.first()

            assertEquals(linkB, datagram.from)
            assertContentEquals(byteArrayOf(2), datagram.bytes)
            assertTrue(linkA != linkB)
        }

    @Test
    fun theHostsSendReachesOnlyTheAddressedGuest() =
        runTest {
            val invite = host.open()
            val a = network.guest()
            val b = network.guest()
            a.connect(invite)
            val linkA = host.guests.value.single()
            b.connect(invite)

            host.send(linkA, byteArrayOf(9))

            assertContentEquals(byteArrayOf(9), a.received.first())
            assertFalse(b.hasPending)
        }

    @Test
    fun connectFailsWithAReasonUnlessTheInviteMatchesTheIssuedOne() =
        runTest {
            val hotspot = Invite.Hotspot("table", "secret", "192.168.49.1", 4000)
            val cases =
                listOf(
                    hotspot to null,
                    hotspot.copy(ssid = "other") to "no network other",
                    hotspot.copy(password = "guess") to "wrong password",
                    hotspot.copy(hostAddress = "192.168.49.2") to "no host at 192.168.49.2:4000",
                    hotspot.copy(port = 4001) to "no host at 192.168.49.1:4001",
                    Invite.WifiAware("table") to "host is on another transport",
                    Invite.PeerToPeer("table") to "host is on another transport",
                )
            val hotspotHost = network.host(hotspot)
            hotspotHost.open()

            for ((invite, reason) in cases) {
                val result = network.guest().connect(invite)

                assertEquals(reason, (result as? ConnectResult.Failed)?.reason, "for $invite")
            }
            assertEquals(1, hotspotHost.guests.value.size)
        }

    @Test
    fun connectToPeerToPeerNeedsTheIssuedService() =
        runTest {
            val invite = network.host(Invite.PeerToPeer("table")).open()

            assertEquals(ConnectResult.Failed("no service other"), network.guest().connect(Invite.PeerToPeer("other")))
            assertEquals(ConnectResult.Connected, network.guest().connect(invite))
        }

    @Test
    fun connectToWifiAwareNeedsTheIssuedServiceAndAnOpenHost() =
        runTest {
            assertEquals(ConnectResult.Failed("no open host"), network.guest().connect(Invite.WifiAware("fake-table")))
            val invite = host.open()

            assertEquals(ConnectResult.Failed("no service other"), network.guest().connect(Invite.WifiAware("other")))
            assertEquals(ConnectResult.Connected, network.guest().connect(invite))
        }

    @Test
    fun closingAGuestDropsItFromTheHostsGuests() =
        runTest {
            val invite = host.open()
            val a = network.guest()
            a.connect(invite)
            assertEquals(1, host.guests.value.size)

            a.close()

            assertTrue(host.guests.value.isEmpty())
            assertFalse(a.hasPending)
        }

    @Test
    fun connectingAgainReplacesTheGuestsEarlierLink() =
        runTest {
            val invite = host.open()
            val a = network.guest()
            a.connect(invite)

            a.connect(invite)

            assertEquals(1, host.guests.value.size)
        }

    @Test
    fun aClosedGuestHasNothingPending() =
        runTest {
            val invite = host.open()
            val a = network.guest()
            a.connect(invite)
            host.send(host.guests.value.single(), byteArrayOf(1))
            assertTrue(a.hasPending)

            host.close()
            assertTrue(a.hasPending)
            a.received.toList()

            assertFalse(a.hasPending)
        }

    @Test
    fun closingTheHostEndsEveryGuestsReceivedAndItsOwn() =
        runTest {
            val invite = host.open()
            val a = network.guest()
            a.connect(invite)
            val linkA = host.guests.value.single()

            host.close()
            host.send(linkA, byteArrayOf(1))
            a.send(byteArrayOf(2))

            assertTrue(host.guests.value.isEmpty())
            assertTrue(a.received.toList().isEmpty())
            assertTrue(host.received.toList().isEmpty())
            assertIs<ConnectResult.Failed>(network.guest().connect(invite))
        }

    @Test
    fun closingAGuestThatNeverConnectedCompletesItsReceived() =
        runTest {
            val guest = network.guest()

            guest.close()

            assertEquals(emptyList(), guest.received.toList())
        }

    @Test
    fun hotspotToStringRedactsThePassword() {
        val text = Invite.Hotspot("table", "s3cret-pw", "192.168.49.1", 4000).toString()

        assertFalse("s3cret-pw" in text)
        assertTrue("table" in text && "192.168.49.1" in text && "4000" in text)
    }
}
