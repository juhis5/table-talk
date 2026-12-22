package app.tabletalk.transport

/** Why [InvitePayload.decode] refused a QR text. */
enum class InviteRejection {
    /** The text doesn't start with `tabletalk:join?`. */
    WRONG_SCHEME,

    /** The text doesn't end with the `end=1` field, so it was cut short. */
    TRUNCATED,

    /** `v` is missing or isn't a version this build reads. */
    UNSUPPORTED_VERSION,

    /** `t` is missing or names a transport this build doesn't know. */
    UNKNOWN_TRANSPORT,

    /** A field the transport needs is missing or empty (only `pw` may be empty). */
    MISSING_FIELD,

    /** `port` isn't a number from 1 to 65535. */
    BAD_PORT,

    /** `ssid` is longer than the 32 bytes of UTF-8 that a Wi-Fi network name can hold. */
    BAD_SSID,

    /**
     * A field has no `key=`, or a value has a malformed or truncated percent escape, escapes that aren't
     * UTF-8, or a raw non-ASCII character.
     */
    BAD_ENCODING,
}

/** The outcome of [InvitePayload.decode]. */
sealed interface InviteDecoding {
    /** The text was a valid invite. */
    data class Decoded(
        val invite: Invite,
    ) : InviteDecoding

    /** The text was refused, for [reason]. */
    data class Rejected(
        val reason: InviteRejection,
    ) : InviteDecoding
}

/**
 * The QR text of an [Invite], shared by both apps. The format is in docs/PROTOCOL.md, "Invite payload".
 */
object InvitePayload {
    private const val PREFIX = "tabletalk:join?"
    private const val VERSION = "1"
    private const val END = "end=1"
    private const val HOTSPOT = "hotspot"
    private const val AWARE = "aware"
    private const val P2P = "p2p"
    private const val MIN_PORT = 1
    private const val MAX_PORT = 65535
    private const val MAX_SSID_BYTES = 32
    private const val HEX_DIGITS = 2
    private const val RADIX = 16
    private const val ASCII_LIMIT = 0x80
    private val UNRESERVED = (('A'..'Z') + ('a'..'z') + ('0'..'9') + "-._~".toList()).toSet()

    /**
     * Writes [invite] as the text for a QR code. Throws [IllegalArgumentException] for an invite that
     * wouldn't scan back unchanged: one [decode] would refuse (an empty SSID, host address or service
     * name, an SSID over 32 bytes, or a port outside 1-65535), or one with a value that isn't valid UTF-16.
     */
    fun encode(invite: Invite): String {
        val fields =
            when (invite) {
                is Invite.Hotspot -> {
                    listOf(
                        "t" to HOTSPOT,
                        "ssid" to invite.ssid,
                        "pw" to invite.password,
                        "ip" to invite.hostAddress,
                        "port" to invite.port.toString(),
                    )
                }

                is Invite.WifiAware -> {
                    listOf("t" to AWARE, "svc" to invite.serviceName)
                }

                is Invite.PeerToPeer -> {
                    listOf("t" to P2P, "svc" to invite.serviceName)
                }
            }
        val query = (listOf("v" to VERSION) + fields).joinToString("&") { (key, value) -> "$key=${escape(value)}" }
        val text = "$PREFIX$query&$END"
        val decoded = decode(text)
        require(decoded == InviteDecoding.Decoded(invite)) { "Invite wouldn't scan back unchanged: $decoded" }
        return text
    }

    /**
     * Reads the text of a scanned QR code. Never throws: text that isn't a valid invite comes back as
     * [InviteDecoding.Rejected] with the reason.
     */
    fun decode(text: String): InviteDecoding {
        if (!text.startsWith(PREFIX)) return reject(InviteRejection.WRONG_SCHEME)
        val parts = text.removePrefix(PREFIX).split('&')
        return parseFields(parts)?.let { read(it, parts.last()) } ?: reject(InviteRejection.BAD_ENCODING)
    }

    private fun read(
        fields: Map<String, String>,
        last: String,
    ): InviteDecoding =
        when {
            last != END || fields["end"] != "1" -> reject(InviteRejection.TRUNCATED)
            fields["v"] != VERSION -> reject(InviteRejection.UNSUPPORTED_VERSION)
            fields["t"] == HOTSPOT -> hotspot(fields)
            fields["t"] == AWARE -> service(fields) { Invite.WifiAware(it) }
            fields["t"] == P2P -> service(fields) { Invite.PeerToPeer(it) }
            else -> reject(InviteRejection.UNKNOWN_TRANSPORT)
        }

    /** Maps each key to its first value, or returns null for a field without `key=` or with a bad encoding. */
    private fun parseFields(parts: List<String>): Map<String, String>? {
        val fields = HashMap<String, String>()
        for (part in parts) {
            val separator = part.indexOf('=')
            val value = unescape(part.substring(separator + 1)).takeIf { separator > 0 } ?: return null
            fields.getOrPut(part.substring(0, separator)) { value }
        }
        return fields
    }

    private fun hotspot(fields: Map<String, String>): InviteDecoding {
        val ssid = fields["ssid"].orEmpty()
        val address = fields["ip"].orEmpty()
        val password = fields["pw"]
        val portText = fields["port"]
        return when {
            ssid.isEmpty() || address.isEmpty() -> reject(InviteRejection.MISSING_FIELD)
            ssid.encodeToByteArray().size > MAX_SSID_BYTES -> reject(InviteRejection.BAD_SSID)
            password == null || portText == null -> reject(InviteRejection.MISSING_FIELD)
            else -> hotspotAt(ssid, password, address, portText)
        }
    }

    private fun hotspotAt(
        ssid: String,
        password: String,
        address: String,
        portText: String,
    ): InviteDecoding {
        val port =
            portText
                .takeIf { text -> text.all { it in '0'..'9' } }
                ?.toIntOrNull()
                ?.takeIf { it in MIN_PORT..MAX_PORT }
        return if (port == null) {
            reject(InviteRejection.BAD_PORT)
        } else {
            InviteDecoding.Decoded(Invite.Hotspot(ssid, password, address, port))
        }
    }

    private fun service(
        fields: Map<String, String>,
        build: (String) -> Invite,
    ): InviteDecoding {
        val name = fields["svc"]?.takeIf { it.isNotEmpty() } ?: return reject(InviteRejection.MISSING_FIELD)
        return InviteDecoding.Decoded(build(name))
    }

    private fun reject(reason: InviteRejection) = InviteDecoding.Rejected(reason)

    private fun escape(value: String): String {
        val out = StringBuilder()
        for (byte in value.encodeToByteArray()) {
            val code = byte.toUByte().toInt()
            if (code.toChar() in UNRESERVED) {
                out.append(code.toChar())
            } else {
                out.append('%').append(code.toString(RADIX).uppercase().padStart(HEX_DIGITS, '0'))
            }
        }
        return out.toString()
    }

    /** Returns null for a bad escape, a raw non-ASCII character, or bytes that aren't UTF-8. */
    private fun unescape(raw: String): String? {
        val bytes = ArrayList<Byte>()
        var i = 0
        while (i < raw.length) {
            val escaped = raw[i] == '%'
            val byte = if (escaped) hexAt(raw, i + 1) else raw[i].code.takeIf { it < ASCII_LIMIT }
            if (byte == null) return null
            bytes.add(byte.toByte())
            i += if (escaped) 1 + HEX_DIGITS else 1
        }
        return runCatching { bytes.toByteArray().decodeToString(throwOnInvalidSequence = true) }.getOrNull()
    }

    private fun hexAt(
        raw: String,
        start: Int,
    ): Int? =
        raw
            .substring(start, minOf(start + HEX_DIGITS, raw.length))
            .takeIf { it.length == HEX_DIGITS && it.all { c -> c in "0123456789abcdefABCDEF" } }
            ?.toInt(RADIX)
}
