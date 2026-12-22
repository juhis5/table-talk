package app.tabletalk.session

import app.tabletalk.protocol.ControlMessage
import app.tabletalk.protocol.RosterEntry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull

// Welcomes come off the network, so a guest only trusts one that fits the seat it holds.
class GuestWelcomeTest {
    @Test
    fun `a welcome that leaves the guest off the roster doesn't seat it`() =
        tableTest {
            host.start()
            val ben = guest("Ben")
            link.loses = { true }
            ben.session.start()
            link.loses = { false }

            val withoutBen = ControlMessage.Welcome(3, listOf(RosterEntry(0, "Ana"))).encode()
            link.send(assertNotNull(ben.transport.link), withoutBen)

            assertEquals(SessionState.Connecting, ben.session.state.value)
        }

    @Test
    fun `a voice whose roster entry is dropped is not heard`() =
        tableTest {
            host.start()
            val ben = seatedGuest()
            val benLink = assertNotNull(ben.transport.link)
            val hidden = listOf(RosterEntry(0, "Ana"), RosterEntry(1, "Ben"), RosterEntry(5, " "))
            link.send(benLink, ControlMessage.Welcome(1, hidden).encode())

            repeat(5) { link.send(benLink, audioPacket(5, it, level = 77)) }
            elapse(200)

            assertEquals(listOf("Ana", "Ben"), ben.session.names())
            assertFalse(77 in ben.audio.heard())
        }

    @Test
    fun `a guest keeps its seat when a welcome names another id`() =
        tableTest {
            host.start()
            val ben = seatedGuest()
            val other = ControlMessage.Welcome(7, listOf(RosterEntry(0, "Ana"), RosterEntry(7, "Zed"))).encode()

            link.send(assertNotNull(ben.transport.link), other)

            assertEquals(listOf("Ana", "Ben"), ben.session.names())
        }
}
