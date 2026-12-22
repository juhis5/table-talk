package app.tabletalk.transport

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class InvitePayloadTest {
    private val hotspot = Invite.Hotspot("DIRECT-ab", "pw123456", "192.168.49.1", 5004)

    @Test
    fun everyInviteSurvivesTheRoundTrip() {
        val invites =
            listOf(
                hotspot,
                Invite.Hotspot("a&b=c;d%e +f", "p@ss=w&rd%41;\u00e9\uD83C\uDFA7", "192.168.49.1", 65535),
                Invite.Hotspot("s", "", "h", 1),
                Invite.Hotspot("s".repeat(32), "pw", "h", 1),
                Invite.Hotspot("\uD83C\uDFA7".repeat(8), "pw", "h", 1),
                Invite.WifiAware("table-talk-\u00fc"),
                Invite.PeerToPeer("_tt._udp & more"),
            )
        for (invite in invites) {
            assertEquals(InviteDecoding.Decoded(invite), InvitePayload.decode(InvitePayload.encode(invite)), "$invite")
        }
    }

    @Test
    fun payloadsHaveTheDocumentedShape() {
        assertEquals(
            "tabletalk:join?v=1&t=hotspot&ssid=a%20b%26&pw=%C3%A9&ip=10.0.0.1&port=5004&end=1",
            InvitePayload.encode(Invite.Hotspot("a b&", "\u00e9", "10.0.0.1", 5004)),
        )
        assertEquals("tabletalk:join?v=1&t=aware&svc=x&end=1", InvitePayload.encode(Invite.WifiAware("x")))
        assertEquals("tabletalk:join?v=1&t=p2p&svc=x&end=1", InvitePayload.encode(Invite.PeerToPeer("x")))
    }

    @Test
    fun badPayloadsAreRejectedWithAReason() {
        val hs = "tabletalk:join?v=1&t=hotspot&ssid=s&pw=p&ip=1.2.3.4"
        val cases =
            listOf(
                "" to InviteRejection.WRONG_SCHEME,
                "https://example.com" to InviteRejection.WRONG_SCHEME,
                "tabletalk:join&end=1" to InviteRejection.WRONG_SCHEME,
                "tabletalk:join?v=2&t=aware&svc=x&end=1" to InviteRejection.UNSUPPORTED_VERSION,
                "tabletalk:join?t=aware&svc=x&end=1" to InviteRejection.UNSUPPORTED_VERSION,
                "tabletalk:join?v=1&t=bluetooth&svc=x&end=1" to InviteRejection.UNKNOWN_TRANSPORT,
                "tabletalk:join?v=1&svc=x&end=1" to InviteRejection.UNKNOWN_TRANSPORT,
                "tabletalk:join?v=1&t=aware&end=1" to InviteRejection.MISSING_FIELD,
                "tabletalk:join?v=1&t=aware&svc&end=1" to InviteRejection.BAD_ENCODING,
                "tabletalk:join?v=1&t=aware&svc=x&=y&end=1" to InviteRejection.BAD_ENCODING,
                "$hs&port=5004&end=1".replace("pw=p", "pw") to InviteRejection.BAD_ENCODING,
                "$hs&port=5004&end=1".replace("&ip=1.2.3.4", "") to InviteRejection.MISSING_FIELD,
                "$hs&port=5004&end=1".replace("&ssid=s", "") to InviteRejection.MISSING_FIELD,
                "$hs&port=5004&end=1".replace("&pw=p", "") to InviteRejection.MISSING_FIELD,
                "$hs&port=5004&end=1".replace("ip=1.2.3.4", "ip=") to InviteRejection.MISSING_FIELD,
                "$hs&port=&end=1" to InviteRejection.BAD_PORT,
                "$hs&port=0&end=1" to InviteRejection.BAD_PORT,
                "$hs&port=65536&end=1" to InviteRejection.BAD_PORT,
                "$hs&port=-1&end=1" to InviteRejection.BAD_PORT,
                "$hs&port=80a&end=1" to InviteRejection.BAD_PORT,
                "$hs&port=5004&end=1".replace("ssid=s", "ssid=${"s".repeat(33)}") to InviteRejection.BAD_SSID,
                "$hs&port=5004&end=1".replace("ssid=s", "ssid=${"%F0%9F%8E%A7".repeat(9)}") to InviteRejection.BAD_SSID,
                "tabletalk:join?v=1&t=aware&svc=%&end=1" to InviteRejection.BAD_ENCODING,
                "tabletalk:join?v=1&t=aware&svc=%4&end=1" to InviteRejection.BAD_ENCODING,
                "tabletalk:join?v=1&t=aware&svc=%zz&end=1" to InviteRejection.BAD_ENCODING,
                "tabletalk:join?v=1&t=aware&svc=%C3&end=1" to InviteRejection.BAD_ENCODING,
                "tabletalk:join?v=1&t=aware&svc=\u00e9&end=1" to InviteRejection.BAD_ENCODING,
                "$hs&port=5004&end=1".replace("ssid=s", "ssid=") to InviteRejection.MISSING_FIELD,
                "tabletalk:join?v=1&t=aware&svc=x" to InviteRejection.TRUNCATED,
                "tabletalk:join?v=1&t=aware&svc=x&end=1&more=1" to InviteRejection.TRUNCATED,
                "tabletalk:join?v=1&t=aware&svc=x&end=2" to InviteRejection.TRUNCATED,
                "tabletalk:join?v=1&t=aware&svc=x&end=0&end=1" to InviteRejection.TRUNCATED,
            )
        for ((text, reason) in cases) {
            assertEquals(InviteDecoding.Rejected(reason), InvitePayload.decode(text), text)
        }
    }

    @Test
    fun everyCutOfAPayloadIsRejected() {
        val invites = listOf(hotspot, Invite.WifiAware("table-talk-\u00fc"), Invite.PeerToPeer("_tt._udp"))
        for (invite in invites) {
            val full = InvitePayload.encode(invite)
            for (length in 0 until full.length) {
                assertEquals(
                    InviteDecoding.Rejected::class,
                    InvitePayload.decode(full.substring(0, length))::class,
                    "$invite cut at $length",
                )
            }
        }
    }

    @Test
    fun theFirstOfDuplicateKeysWins() {
        assertEquals(
            InviteDecoding.Decoded(Invite.WifiAware("a")),
            InvitePayload.decode("tabletalk:join?v=1&t=aware&svc=a&svc=b&end=1"),
        )
    }

    @Test
    fun anInviteItsOwnDecodeWouldRejectIsNotEncoded() {
        val unusable =
            listOf(
                Invite.Hotspot("", "pw", "10.0.0.1", 5004),
                Invite.Hotspot("s", "pw", "", 5004),
                Invite.Hotspot("s", "pw", "10.0.0.1", 0),
                Invite.Hotspot("s", "pw", "10.0.0.1", 65536),
                Invite.Hotspot("s".repeat(33), "pw", "10.0.0.1", 5004),
                Invite.Hotspot("s", "pw\uD83C", "10.0.0.1", 5004),
                Invite.WifiAware("lone \uDFA7 surrogate"),
                Invite.WifiAware(""),
                Invite.PeerToPeer(""),
            )
        for (invite in unusable) {
            assertFailsWith<IllegalArgumentException>("$invite") { InvitePayload.encode(invite) }
        }
    }
}
