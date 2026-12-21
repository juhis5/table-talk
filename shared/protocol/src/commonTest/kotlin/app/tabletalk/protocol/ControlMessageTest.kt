package app.tabletalk.protocol

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

/** Golden fixtures: the hex below is the v1 control wire format. Never edit one to make a test pass. */
class ControlMessageTest {
    private class Fixture(
        val name: String,
        val hex: String,
        val message: ControlMessage,
    )

    private val fixtures =
        listOf(
            Fixture("hello", "810103416e61", ControlMessage.Hello("Ana")),
            Fixture(
                name = "welcome with two participants",
                hex = "810202" + "02" + "0003486572" + "0103426f62",
                message =
                    ControlMessage.Welcome(
                        guestSenderId = 2,
                        roster = listOf(RosterEntry(0, "Her"), RosterEntry(1, "Bob")),
                    ),
            ),
            Fixture("hello with multi-byte name", "810106c3a96ce29c9c", ControlMessage.Hello("él✜")),
            Fixture("welcome with empty roster", "81020700", ControlMessage.Welcome(7, emptyList())),
        )

    @Test
    fun encodesEveryFixtureToItsExactBytes() {
        for (fixture in fixtures) {
            assertEquals(fixture.hex, fixture.message.encode().toHexString(), fixture.name)
        }
    }

    @Test
    fun decodesEveryFixtureToItsMessage() {
        for (fixture in fixtures) {
            val result = ControlMessage.decode(fixture.hex.hexToByteArray())

            assertEquals(fixture.message, assertIs<ControlDecodeResult.Decoded>(result, fixture.name).message)
        }
    }

    @Test
    fun acceptsNamesOfExactlyThirtyTwoBytes() {
        val hello = ControlMessage.Hello("a".repeat(32))

        assertEquals(hello, assertIs<ControlDecodeResult.Decoded>(ControlMessage.decode(hello.encode())).message)
    }

    @Test
    fun acceptsTheLargestSenderIdAndA255EntryRoster() {
        val roster = List(255) { RosterEntry(it, "p") }
        val welcome = ControlMessage.Welcome(255, roster)

        assertEquals(welcome, assertIs<ControlDecodeResult.Decoded>(ControlMessage.decode(welcome.encode())).message)
    }

    @Test
    fun refusesToEncodeARosterThatGrewPastTheLimitAfterConstruction() {
        val roster = MutableList(255) { RosterEntry(it, "p") }
        val welcome = ControlMessage.Welcome(1, roster)
        roster += RosterEntry(255, "p")

        assertFailsWith<IllegalArgumentException> { welcome.encode() }
    }

    @Test
    fun rejectsInvalidMessagesOnConstruction() {
        assertFailsWith<IllegalArgumentException> { ControlMessage.Hello("") }
        assertFailsWith<IllegalArgumentException> { ControlMessage.Hello("a".repeat(33)) }
        assertFailsWith<IllegalArgumentException> { ControlMessage.Hello("é".repeat(17)) }
        assertFailsWith<IllegalArgumentException> { ControlMessage.Hello("\uD800") }
        assertFailsWith<IllegalArgumentException> { RosterEntry(1, "a\uDC00") }
        assertFailsWith<IllegalArgumentException> { RosterEntry(256, "a") }
        assertFailsWith<IllegalArgumentException> { RosterEntry(-1, "a") }
        assertFailsWith<IllegalArgumentException> { RosterEntry(1, "") }
        assertFailsWith<IllegalArgumentException> { ControlMessage.Welcome(256, emptyList()) }
        assertFailsWith<IllegalArgumentException> { ControlMessage.Welcome(-1, emptyList()) }
        assertFailsWith<IllegalArgumentException> {
            ControlMessage.Welcome(1, List(256) { RosterEntry(0, "a") })
        }
    }

    @Test
    fun dropsMalformedMessages() {
        val malformed =
            mapOf(
                "only the marker" to "81",
                "unknown type 0" to "81000141",
                "unknown type 3" to "81030141",
                "hello without length" to "8101",
                "hello zero length" to "810100",
                "hello length over 32" to "810121" + "41".repeat(33),
                "hello length past the end" to "810103" + "4142",
                "hello trailing bytes" to "8101014142",
                "hello invalid utf-8" to "810102c328",
                "hello truncated utf-8" to "810101c3",
                "welcome without roster count" to "810202",
                "welcome without sender id" to "8102",
                "welcome roster count too high" to "81020202" + "000141",
                "welcome roster count too low" to "81020200" + "000141",
                "welcome entry cut short" to "8102020100",
                "welcome entry zero length" to "810202010000",
                "welcome entry length over 32" to "8102020100" + "21" + "41".repeat(33),
                "welcome entry length past the end" to "81020201000341",
                "welcome trailing bytes" to "81020201000141ff",
                "welcome invalid utf-8" to "810202010002c328",
            )
        for ((name, hex) in malformed) {
            val result = ControlMessage.decode(hex.hexToByteArray())

            assertIs<ControlDecodeResult.Malformed>(result, name)
        }
    }

    @Test
    fun dropsEmptyInput() {
        assertIs<ControlDecodeResult.NotControl>(ControlMessage.decode(byteArrayOf()))
    }

    @Test
    fun dropsAudioPackets() {
        val audio = Packet(PacketHeader(1, 2, 3L), byteArrayOf(1, 2, 3)).encode()

        assertIs<ControlDecodeResult.NotControl>(ControlMessage.decode(audio))
    }

    @Test
    fun audioDecodeRejectsControlMessagesAsUnknownVersion() {
        val hello = ControlMessage.Hello("Ana Maria Lopez").encode()
        val welcome = ControlMessage.Welcome(1, List(3) { RosterEntry(it, "Bob") }).encode()

        for (bytes in listOf(hello, welcome)) {
            assertEquals(DecodeResult.UnknownVersion(0x81), Packet.decode(bytes))
        }
    }

    @Test
    fun audioDecodeRejectsShortControlMessagesAsTooShort() {
        assertEquals(DecodeResult.TooShort, Packet.decode(ControlMessage.Hello("Ana").encode()))
    }
}
