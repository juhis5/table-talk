package app.tabletalk.transport

import kotlinx.coroutines.flow.first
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
    fun connectFailsForAnInviteTheHostDidNotIssue() =
        runTest {
            host.open()

            val result = network.guest().connect(Invite.WifiAware("other"))

            assertIs<ConnectResult.Failed>(result)
            assertIs<ConnectResult.Failed>(network.guest().connect(Invite.Hotspot("ssid", "pw", "192.168.1.1", 4000)))
            assertTrue(host.guests.value.isEmpty())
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
        }
}
