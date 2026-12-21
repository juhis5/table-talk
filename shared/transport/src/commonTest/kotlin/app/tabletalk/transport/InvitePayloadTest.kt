package app.tabletalk.transport

import kotlin.test.Test
import kotlin.test.assertEquals

class InvitePayloadTest {
    private val hotspot = Invite.Hotspot("DIRECT-ab", "pw123456", "192.168.49.1", 5004)

    @Test
    fun everyInviteSurvivesTheRoundTrip() {
        val invites =
            listOf(
                hotspot,
                Invite.Hotspot("a&b=c;d%e +f", "p@ss=w&rd%41;\u00e9\uD83C\uDFA7", "192.168.49.1", 65535),
                Invite.Hotspot("", "", "h", 1),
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
            "tabletalk:join?v=1&t=hotspot&ssid=a%20b%26&pw=%C3%A9&ip=10.0.0.1&port=5004",
            InvitePayload.encode(Invite.Hotspot("a b&", "\u00e9", "10.0.0.1", 5004)),
        )
        assertEquals("tabletalk:join?v=1&t=aware&svc=x", InvitePayload.encode(Invite.WifiAware("x")))
        assertEquals("tabletalk:join?v=1&t=p2p&svc=x", InvitePayload.encode(Invite.PeerToPeer("x")))
    }

    @Test
    fun badPayloadsAreRejectedWithAReason() {
        val hs = "tabletalk:join?v=1&t=hotspot&ssid=s&pw=p&ip=1.2.3.4"
        val cases =
            listOf(
                "" to InviteRejection.WRONG_SCHEME,
                "https://example.com" to InviteRejection.WRONG_SCHEME,
                "tabletalk:join" to InviteRejection.WRONG_SCHEME,
                "tabletalk:join?v=2&t=aware&svc=x" to InviteRejection.UNSUPPORTED_VERSION,
                "tabletalk:join?t=aware&svc=x" to InviteRejection.UNSUPPORTED_VERSION,
                "tabletalk:join?v=1&t=bluetooth&svc=x" to InviteRejection.UNKNOWN_TRANSPORT,
                "tabletalk:join?v=1&svc=x" to InviteRejection.UNKNOWN_TRANSPORT,
                "tabletalk:join?v=1&t=aware" to InviteRejection.MISSING_FIELD,
                "tabletalk:join?v=1&t=aware&svc" to InviteRejection.MISSING_FIELD,
                "$hs&port=5004".replace("&ip=1.2.3.4", "") to InviteRejection.MISSING_FIELD,
                "$hs&port=5004".replace("&ssid=s", "") to InviteRejection.MISSING_FIELD,
                "$hs&port=5004".replace("&pw=p", "") to InviteRejection.MISSING_FIELD,
                "$hs&port=5004".replace("ip=1.2.3.4", "ip=") to InviteRejection.MISSING_FIELD,
                "$hs&port=" to InviteRejection.BAD_PORT,
                "$hs&port=0" to InviteRejection.BAD_PORT,
                "$hs&port=65536" to InviteRejection.BAD_PORT,
                "$hs&port=-1" to InviteRejection.BAD_PORT,
                "$hs&port=80a" to InviteRejection.BAD_PORT,
                "tabletalk:join?v=1&t=aware&svc=%" to InviteRejection.BAD_ENCODING,
                "tabletalk:join?v=1&t=aware&svc=%4" to InviteRejection.BAD_ENCODING,
                "tabletalk:join?v=1&t=aware&svc=%zz" to InviteRejection.BAD_ENCODING,
                "tabletalk:join?v=1&t=aware&svc=%C3" to InviteRejection.BAD_ENCODING,
            )
        for ((text, reason) in cases) {
            assertEquals(InviteDecoding.Rejected(reason), InvitePayload.decode(text), text)
        }
    }

    @Test
    fun everyCutOfAPayloadIsRejectedOrStillAValidInvite() {
        val full = InvitePayload.encode(hotspot)
        // Cutting inside the port may leave a shorter valid port; every earlier cut must be rejected.
        for (length in 0 until full.length - 3) {
            assertEquals(
                InviteDecoding.Rejected::class,
                InvitePayload.decode(full.substring(0, length))::class,
                "cut at $length",
            )
        }
    }
}
