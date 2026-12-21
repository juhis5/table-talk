package app.tabletalk.protocol

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

/** Golden fixtures: the hex below is the v1 wire format. Never edit one to make a test pass. */
class PacketTest {
    private class Fixture(
        val name: String,
        val hex: String,
        val packet: Packet,
    )

    private val fixtures =
        listOf(
            Fixture(
                name = "typical header",
                hex = "012a0312344d2f9a01",
                packet = Packet(PacketHeader(3, 0x1234, 0x4D2F9A01L, flags = 0x2A), byteArrayOf()),
            ),
            Fixture(
                name = "maximum values",
                hex = "01ffffffffffffffff",
                packet = Packet(PacketHeader(255, 65535, 0xFFFFFFFFL, flags = 255), byteArrayOf()),
            ),
            Fixture(
                name = "short payload",
                hex = "010007000a0000bb80f8fffe",
                packet =
                    Packet(
                        PacketHeader(7, 10, 48_000L),
                        byteArrayOf(0xF8.toByte(), 0xFF.toByte(), 0xFE.toByte()),
                    ),
            ),
        )

    @Test
    fun encodesEveryFixtureToItsExactBytes() {
        for (fixture in fixtures) {
            assertEquals(fixture.hex, fixture.packet.encode().toHexString(), fixture.name)
        }
    }

    @Test
    fun decodesEveryFixtureToItsPacket() {
        for (fixture in fixtures) {
            val result = Packet.decode(fixture.hex.hexToByteArray())

            val decoded = assertIs<DecodeResult.Decoded>(result, fixture.name).packet
            assertEquals(fixture.packet.header, decoded.header, fixture.name)
            assertContentEquals(fixture.packet.payload, decoded.payload, fixture.name)
        }
    }

    @Test
    fun decodesEveryFixtureHeaderWithoutThePayload() {
        for (fixture in fixtures) {
            val result = Packet.decodeHeader(fixture.hex.hexToByteArray())

            assertEquals(HeaderResult.Read(fixture.packet.header), result, fixture.name)
        }
    }

    @Test
    fun headerReadRejectsShortInputAndUnknownVersions() {
        assertEquals(HeaderResult.TooShort, Packet.decodeHeader(ByteArray(8) { 1 }))
        for (version in listOf(0, 2, 255)) {
            val bytes =
                fixtures
                    .first()
                    .hex
                    .hexToByteArray()
                    .also { it[0] = version.toByte() }

            assertEquals(HeaderResult.UnknownVersion(version), Packet.decodeHeader(bytes), "version $version")
        }
    }

    @Test
    fun rejectsInputShorterThanTheHeader() {
        for (size in 0..8) {
            assertEquals(DecodeResult.TooShort, Packet.decode(ByteArray(size) { 1 }), "size $size")
        }
    }

    @Test
    fun rejectsAnUnknownVersion() {
        for (version in listOf(0, 2, 255)) {
            val bytes =
                fixtures
                    .first()
                    .hex
                    .hexToByteArray()
                    .also { it[0] = version.toByte() }

            assertEquals(DecodeResult.UnknownVersion(version), Packet.decode(bytes), "version $version")
        }
    }

    @Test
    fun rejectsFieldValuesOutOfRange() {
        assertFailsWith<IllegalArgumentException> { PacketHeader(-1, 0, 0L) }
        assertFailsWith<IllegalArgumentException> { PacketHeader(256, 0, 0L) }
        assertFailsWith<IllegalArgumentException> { PacketHeader(0, -1, 0L) }
        assertFailsWith<IllegalArgumentException> { PacketHeader(0, 65536, 0L) }
        assertFailsWith<IllegalArgumentException> { PacketHeader(0, 0, -1L) }
        assertFailsWith<IllegalArgumentException> { PacketHeader(0, 0, 0x1_0000_0000L) }
        assertFailsWith<IllegalArgumentException> { PacketHeader(0, 0, 0L, flags = -1) }
        assertFailsWith<IllegalArgumentException> { PacketHeader(0, 0, 0L, flags = 256) }
    }
}
