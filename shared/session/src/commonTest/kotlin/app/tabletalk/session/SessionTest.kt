package app.tabletalk.session

import app.tabletalk.protocol.ControlDecodeResult
import app.tabletalk.protocol.ControlMessage
import app.tabletalk.protocol.Packet
import app.tabletalk.protocol.PacketHeader
import app.tabletalk.protocol.RosterEntry
import app.tabletalk.roster.ParticipantId
import app.tabletalk.transport.GuestLink
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A table in memory: one host phone and any number of guest phones on virtual time. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class Phones(
    private val test: TestScope,
) {
    val link = FakeHost()
    val hostAudio = FakeAudio()
    val host = HostSession("Ana", link, hostAudio.audio, test.backgroundScope)

    class Guest(
        val transport: FakeGuest,
        val audio: FakeAudio,
        val session: GuestSession,
    )

    fun guest(name: String = "Ben"): Guest {
        val transport = FakeGuest(link)
        val audio = FakeAudio()
        return Guest(transport, audio, GuestSession(name, INVITE, transport, audio.audio, test.backgroundScope))
    }

    fun seatedGuest(name: String = "Ben"): Guest = guest(name).also { it.session.start() }

    fun elapse(millis: Long) {
        test.advanceTimeBy(millis)
        test.testScheduler.runCurrent()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
internal fun tableTest(body: suspend Phones.() -> Unit) = runTest(UnconfinedTestDispatcher()) { Phones(this).body() }

// Safe casts: a session in the wrong state gives null, which fails the assertion that reads it.
internal fun Session.names(): List<String>? = active()?.roster?.participants?.map { it.name }

private fun Session.active() = state.value as? SessionState.Active

private fun Session.ownId(): ParticipantId? = active()?.ownId

private fun Session.ended() = state.value as? SessionState.Ended

private fun audioPacket(
    senderId: Int,
    sequence: Int,
    level: Int,
): ByteArray = Packet(PacketHeader(senderId, sequence, sequence * 480L), byteArrayOf(level.toByte(), 0)).encode()

class SessionTest {
    @Test
    fun `a host starts a table and is alone on the roster`() =
        tableTest {
            host.start()

            assertEquals(listOf("Ana"), host.names())
            assertEquals(ParticipantId("0"), host.ownId())
            assertEquals(INVITE, host.invite.value)
            assertTrue(hostAudio.microphone.isOn)
            assertTrue(hostAudio.speaker.isOn)
            assertFalse(hostAudio.isEncoderClosed)
            assertFalse(link.isClosed)
        }

    @Test
    fun `a session does nothing until started`() =
        tableTest {
            val ben = guest()

            assertEquals(SessionState.Idle, host.state.value)
            assertEquals(SessionState.Idle, ben.session.state.value)
            assertNull(host.invite.value)
            assertFalse(link.isOpen)
        }

    @Test
    fun `a guest joins with a sender id and both rosters list both`() =
        tableTest {
            host.start()

            val ben = seatedGuest()

            assertEquals(listOf("Ana", "Ben"), host.names())
            assertEquals(listOf("Ana", "Ben"), ben.session.names())
            assertEquals(ParticipantId("1"), ben.session.ownId())
            assertTrue(ben.audio.microphone.isOn)
        }

    @Test
    fun `everyone learns about a later guest`() =
        tableTest {
            host.start()
            val ben = seatedGuest("Ben")

            val cleo = seatedGuest("Cleo")

            assertEquals(listOf("Ana", "Ben", "Cleo"), ben.session.names())
            assertEquals(listOf("Ana", "Ben", "Cleo"), cleo.session.names())
            assertEquals(ParticipantId("2"), cleo.session.ownId())
        }

    @Test
    fun `a guest repeats hello every 250 ms until welcomed`() =
        tableTest {
            host.start()
            link.loses = { true }
            val ben = seatedGuest()
            assertEquals(SessionState.Connecting, ben.session.state.value)

            elapse(500)
            assertEquals(3, ben.transport.sent.size)
            link.loses = { false }
            elapse(250)

            assertEquals(listOf("Ana", "Ben"), ben.session.names())
            val sent = ben.transport.sent.size
            elapse(1000)
            assertEquals(sent, ben.transport.sent.size)
        }

    @Test
    fun `the host repeats the welcome so a lost one is made up within a second`() =
        tableTest {
            host.start()
            val ben = seatedGuest("Ben")
            link.loses = { true }
            seatedGuest("Cleo")
            link.loses = { false }
            assertEquals(listOf("Ana", "Ben"), ben.session.names())

            elapse(1000)

            assertEquals(listOf("Ana", "Ben", "Cleo"), ben.session.names())
        }

    @Test
    fun `the guest's and the host's voices reach each other's mix and never their own`() =
        tableTest {
            host.start()
            val ben = seatedGuest()

            ben.audio.speak(level = 1000, frames = 8)
            hostAudio.speak(level = 2000, frames = 8)
            elapse(200)

            assertEquals(setOf(1000), hostAudio.heard())
            assertEquals(setOf(2000), ben.audio.heard())
        }

    @Test
    fun `the host relays one guest's voice to another and mixes both`() =
        tableTest {
            host.start()
            val ben = seatedGuest("Ben")
            val cleo = seatedGuest("Cleo")

            ben.audio.speak(level = 1000, frames = 8)
            cleo.audio.speak(level = 300, frames = 8)
            elapse(200)

            assertEquals(setOf(1300), hostAudio.heard())
            assertEquals(setOf(300), ben.audio.heard())
            assertEquals(setOf(1000), cleo.audio.heard())
        }

    @Test
    fun `a lost frame is concealed`() =
        tableTest {
            host.start()
            val ben = seatedGuest()
            val from = assertNotNull(ben.transport.link)

            listOf(0, 1, 2, 3, 5, 6, 7, 8).forEach { link.deliver(from, audioPacket(1, it, level = 100)) }
            elapse(200)

            val expected = List(4) { 100 } + CONCEALED + List(4) { 100 }
            assertEquals(
                expected,
                hostAudio.speaker.played
                    .dropWhile { it == 0 }
                    .take(expected.size),
            )
        }

    @Test
    fun `a sender that restarts gets a fresh decoder`() =
        tableTest {
            host.start()
            val ben = seatedGuest()
            val from = assertNotNull(ben.transport.link)
            link.deliver(from, audioPacket(1, 0, level = 100))
            assertEquals(1, hostAudio.decoders.size)

            repeat(4) { link.deliver(from, audioPacket(1, 5000 + it, level = 100)) }
            elapse(10)

            assertEquals(2, hostAudio.decoders.size)
            assertEquals(1, hostAudio.decoders.last().decoded)
            assertTrue(hostAudio.decoders.first().isClosed)
            assertFalse(hostAudio.decoders.last().isClosed)
        }

    @Test
    fun `the host ignores audio under a sender id that is not the link's own`() =
        tableTest {
            host.start()
            seatedGuest("Ben")
            val cleo = seatedGuest("Cleo")
            val from = assertNotNull(cleo.transport.link)

            repeat(8) { link.deliver(from, audioPacket(1, it, level = 100)) }
            repeat(8) { link.deliver(GuestLink(99), audioPacket(2, it, level = 100)) }
            elapse(200)

            assertEquals(emptySet(), hostAudio.heard())
        }

    @Test
    fun `unreadable bytes are ignored`() =
        tableTest {
            host.start()
            val ben = seatedGuest()
            val from = assertNotNull(ben.transport.link)
            val malformed = byteArrayOf(0x81.toByte(), 9)

            listOf(byteArrayOf(), byteArrayOf(1, 2), malformed, ControlMessage.Welcome(1, emptyList()).encode())
                .forEach {
                    link.deliver(from, it)
                    link.send(from, it.takeIf { bytes -> bytes.size < 3 } ?: malformed)
                }

            assertEquals(listOf("Ana", "Ben"), host.names())
            assertEquals(listOf("Ana", "Ben"), ben.session.names())
        }

    @Test
    fun `a guest leaves and drops off the host's roster`() =
        tableTest {
            host.start()
            val ben = seatedGuest("Ben")
            val cleo = seatedGuest("Cleo")
            ben.audio.speak(level = 1000, frames = 2)
            elapse(50)

            val from = assertNotNull(ben.transport.link)

            ben.session.leave()
            elapse(10)

            assertEquals(listOf("Ana", "Cleo"), host.names())
            assertEquals(listOf("Ana", "Cleo"), cleo.session.names())
            assertEquals(SessionState.Ended(null), ben.session.state.value)
            assertTrue(hostAudio.decoders.first().isClosed)
            var relayed = 0
            link.loses = { bytes -> (bytes[0] == 1.toByte()).also { if (it) relayed++ } }
            link.deliver(from, audioPacket(1, 100, level = 100))
            assertEquals(0, relayed)
        }

    @Test
    fun `a voice that stops leaves silence behind`() =
        tableTest {
            host.start()
            val ben = seatedGuest()

            ben.audio.speak(level = 1000, frames = 8)
            elapse(500)

            assertEquals(0, hostAudio.speaker.played.last())
        }

    @Test
    fun `an unchanged table is only welcomed once a second`() =
        tableTest {
            host.start()
            repeat(2) { seatedGuest("Guest $it") }
            var welcomes = 0
            link.loses = { bytes ->
                val decoded = ControlMessage.decode(bytes) as? ControlDecodeResult.Decoded
                if (decoded?.message is ControlMessage.Welcome) welcomes++
                false
            }

            elapse(2000)

            assertEquals(4, welcomes)
        }

    @Test
    fun `a hello at a full table changes nothing for the seated guests`() =
        tableTest {
            host.start()
            repeat(7) { seatedGuest("Guest $it") }
            var welcomes = 0
            link.loses = { bytes ->
                val decoded = ControlMessage.decode(bytes) as? ControlDecodeResult.Decoded
                if (decoded?.message is ControlMessage.Welcome) welcomes++
                false
            }

            val late = seatedGuest("Late")
            elapse(500)

            assertEquals(0, welcomes)
            assertEquals(SessionState.Connecting, late.session.state.value)
        }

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
    fun `a guest keeps its seat when a welcome names another id`() =
        tableTest {
            host.start()
            val ben = seatedGuest()
            val other = ControlMessage.Welcome(7, listOf(RosterEntry(0, "Ana"), RosterEntry(7, "Zed"))).encode()

            link.send(assertNotNull(ben.transport.link), other)

            assertEquals(listOf("Ana", "Ben"), ben.session.names())
        }

    @Test
    fun `leaving before the work is dispatched still releases the link`() =
        runTest {
            val phones = Phones(this)
            phones.host.start()
            phones.host.leave()

            testScheduler.runCurrent()

            assertEquals(SessionState.Ended(null), phones.host.state.value)
            assertTrue(phones.link.isClosed)
        }

    @Test
    fun `leaving releases the microphone speaker and codecs`() =
        tableTest {
            host.start()
            val ben = seatedGuest()
            ben.audio.speak(level = 1000)
            hostAudio.speak(level = 2000)
            elapse(50)
            hostAudio.speak(level = 2000, frames = 3)

            host.leave()

            assertTrue(hostAudio.microphone.queued.isEmpty())
            assertEquals(SessionState.Ended(null), host.state.value)
            assertTrue(link.isClosed)
            assertFalse(hostAudio.microphone.isOn)
            assertFalse(hostAudio.speaker.isOn)
            assertTrue(hostAudio.isEncoderClosed)
            assertTrue(hostAudio.decoders.all { it.isClosed })
            assertNull(host.invite.value)
        }

    @Test
    fun `a left session stays ended`() =
        tableTest {
            host.start()
            host.leave()

            host.start()

            assertEquals(SessionState.Ended(null), host.state.value)
            assertFalse(link.isOpen)
        }

    @Test
    fun `losing the host ends the guest's session with a reason`() =
        tableTest {
            host.start()
            val ben = seatedGuest()

            link.close()

            assertEquals("Lost the connection to the host", ben.session.ended()?.reason)
            assertFalse(ben.audio.microphone.isOn)
            assertTrue(ben.audio.isEncoderClosed)
        }

    @Test
    fun `losing the transport ends the host's session with a reason`() =
        tableTest {
            host.start()

            link.close()

            assertEquals("The table's connection was lost", host.ended()?.reason)
        }

    @Test
    fun `a link that throws ends the session with its reason`() =
        tableTest {
            link.openFailure = IllegalStateException("hotspot refused")

            host.start()

            assertEquals("The connection failed: hotspot refused", host.ended()?.reason)
        }

    @Test
    fun `a link that throws while closing still ends the session`() =
        tableTest {
            host.start()
            link.closeFailure = IllegalStateException("socket stuck")

            host.leave()

            assertEquals(SessionState.Ended(null), host.state.value)
        }

    @Test
    fun `a guest that can't reach the host ends with a reason`() =
        tableTest {
            val ben = seatedGuest()

            assertEquals("Couldn't reach the host", ben.session.ended()?.reason)
            assertTrue(ben.audio.isEncoderClosed)
        }

    @Test
    fun `a full table ignores further hellos`() =
        tableTest {
            host.start()
            repeat(7) { seatedGuest("Guest $it") }

            val late = seatedGuest("Late")

            assertEquals(8, host.names()?.size)
            assertEquals(SessionState.Connecting, late.session.state.value)
        }

    @Test
    fun `a sender id is not handed to the next guest straight away`() =
        tableTest {
            host.start()
            seatedGuest("Ben").session.leave()
            elapse(10)

            val cleo = seatedGuest("Cleo")

            assertEquals(ParticipantId("2"), cleo.session.ownId())
        }

    @Test
    fun `sender ids wrap past 255 and skip the host and those in use`() =
        tableTest {
            host.start()
            val ben = seatedGuest("Ben")
            repeat(254) {
                seatedGuest("Visitor").session.leave()
                elapse(10)
            }

            val cleo = seatedGuest("Cleo")

            assertEquals(ParticipantId("1"), ben.session.ownId())
            assertEquals(ParticipantId("2"), cleo.session.ownId())
        }

    @Test
    fun `names are cut to what the protocol carries`() =
        tableTest {
            host.start()

            seatedGuest("a".repeat(31) + "é")
            seatedGuest("   ")
            seatedGuest("b".repeat(32))

            assertEquals(listOf("Ana", "a".repeat(31), "Phone", "b".repeat(32)), host.names())
        }

    @Test
    fun `a blank name in a hello is not seated`() =
        tableTest {
            host.start()
            val silent = FakeGuest(link)
            silent.connect(INVITE)

            silent.send(ControlMessage.Hello(" ").encode())

            assertEquals(listOf("Ana"), host.names())
        }

    @Test
    fun `a late hello from a guest that left is not seated`() =
        tableTest {
            host.start()

            link.deliver(GuestLink(42), ControlMessage.Hello("Ghost").encode())

            assertEquals(listOf("Ana"), host.names())
        }

    @Test
    fun `a repeated hello is answered and keeps the seat`() =
        tableTest {
            host.start()
            link.loses = { true }
            val ben = seatedGuest()
            link.loses = { false }

            elapse(250)

            assertEquals(listOf("Ana", "Ben"), host.names())
            assertEquals(ParticipantId("1"), ben.session.ownId())
        }

    @Test
    fun `a guest survives a welcome with blank repeated or extra entries`() =
        tableTest {
            host.start()
            val ben = seatedGuest()
            val entries = List(9) { RosterEntry(it, "P$it") } + RosterEntry(0, "Twin") + RosterEntry(20, " ")

            link.send(assertNotNull(ben.transport.link), ControlMessage.Welcome(1, entries).encode())

            assertEquals(List(9) { "P$it" }, ben.session.names())
        }

    @Test
    fun `hello carries the guest's name`() =
        tableTest {
            host.start()
            val ben = seatedGuest()

            val hello = ControlMessage.decode(ben.transport.sent.first())

            assertEquals(ControlDecodeResult.Decoded(ControlMessage.Hello("Ben")), hello)
        }
}
