package app.tabletalk.transport

/** Why [InvitePayload.decode] refused a QR text. */
enum class InviteRejection {
    /** The text doesn't start with `tabletalk:join?`. */
    WRONG_SCHEME,

    /** `v` is missing or isn't a version this build reads. */
    UNSUPPORTED_VERSION,

    /** `t` is missing or names a transport this build doesn't know. */
    UNKNOWN_TRANSPORT,

    /** A field the transport needs is missing or empty. */
    MISSING_FIELD,

    /** `port` isn't a number from 1 to 65535. */
    BAD_PORT,

    /** A value has a malformed or truncated percent escape, or escapes that aren't UTF-8. */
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
 * The QR text of an [Invite], shared by both apps (docs/PROTOCOL.md, "Invite payload").
 *
 * Format, version 1: `tabletalk:join?v=1&t=<transport>&<field>=<value>&...` where the transport is
 * `hotspot` (`ssid`, `pw`, `ip`, `port`), `aware` (`svc`) or `p2p` (`svc`). Values are UTF-8,
 * percent-encoded: every byte except `A-Z a-z 0-9 - . _ ~` becomes `%XX`. Unknown extra fields are
 * ignored, so a later build can add one without bumping the version.
 */
object InvitePayload {
    private const val PREFIX = "tabletalk:join?"
    private const val VERSION = "1"
    private const val MIN_PORT = 1
    private const val MAX_PORT = 65535
    private const val HEX = "0123456789ABCDEF"
    private const val BYTE_MASK = 0xFF
    private const val NIBBLE_BITS = 4
    private const val NIBBLE_MASK = 0x0F
    private const val RADIX = 16
    private const val ASCII_LIMIT = 128
    private const val ESCAPE_LENGTH = 3

    fun encode(invite: Invite): String {
        val fields =
            when (invite) {
                is Invite.Hotspot -> {
                    listOf(
                        "t" to "hotspot",
                        "ssid" to invite.ssid,
                        "pw" to invite.password,
                        "ip" to invite.hostAddress,
                        "port" to invite.port.toString(),
                    )
                }

                is Invite.WifiAware -> {
                    listOf("t" to "aware", "svc" to invite.serviceName)
                }

                is Invite.PeerToPeer -> {
                    listOf("t" to "p2p", "svc" to invite.serviceName)
                }
            }
        return PREFIX + (listOf("v" to VERSION) + fields).joinToString("&") { (key, value) -> "$key=${escape(value)}" }
    }

    fun decode(text: String): InviteDecoding {
        if (!text.startsWith(PREFIX)) return reject(InviteRejection.WRONG_SCHEME)
        return parseFields(text.removePrefix(PREFIX))?.let(::build) ?: reject(InviteRejection.BAD_ENCODING)
    }

    private fun parseFields(query: String): Map<String, String>? {
        val fields = HashMap<String, String>()
        for (part in query.split('&')) {
            val value = unescape(part.substringAfter('=', "")) ?: return null
            fields.getOrPut(part.substringBefore('=')) { value }
        }
        return fields
    }

    private fun build(fields: Map<String, String>): InviteDecoding =
        when {
            fields["v"] != VERSION -> reject(InviteRejection.UNSUPPORTED_VERSION)
            fields["t"] == "hotspot" -> hotspot(fields)
            fields["t"] == "aware" -> service(fields) { Invite.WifiAware(it) }
            fields["t"] == "p2p" -> service(fields) { Invite.PeerToPeer(it) }
            else -> reject(InviteRejection.UNKNOWN_TRANSPORT)
        }

    private fun hotspot(fields: Map<String, String>): InviteDecoding =
        when {
            fields["ssid"] == null || fields["pw"] == null -> {
                reject(InviteRejection.MISSING_FIELD)
            }

            fields["ip"].isNullOrEmpty() || fields["port"] == null -> {
                reject(InviteRejection.MISSING_FIELD)
            }

            else -> {
                hotspotAt(
                    fields.getValue("ssid"),
                    fields.getValue("pw"),
                    fields.getValue("ip"),
                    fields.getValue("port"),
                )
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
        val name = fields["svc"]
        return if (name.isNullOrEmpty()) reject(InviteRejection.MISSING_FIELD) else InviteDecoding.Decoded(build(name))
    }

    private fun reject(reason: InviteRejection) = InviteDecoding.Rejected(reason)

    private fun escape(value: String): String {
        val out = StringBuilder()
        for (byte in value.encodeToByteArray()) {
            val code = byte.toInt() and BYTE_MASK
            if (isUnreserved(code)) {
                out.append(code.toChar())
            } else {
                out.append('%').append(HEX[code shr NIBBLE_BITS]).append(HEX[code and NIBBLE_MASK])
            }
        }
        return out.toString()
    }

    private fun isUnreserved(code: Int): Boolean =
        code.toChar().let { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' || it in "-._~" } && code < ASCII_LIMIT

    /** Returns null for a bad escape or bytes that aren't UTF-8. */
    private fun unescape(raw: String): String? {
        val bytes = ArrayList<Byte>()
        var i = 0
        while (i < raw.length) {
            if (raw[i] != '%') {
                raw.substring(i, i + 1).encodeToByteArray().forEach { bytes.add(it) }
                i++
                continue
            }
            val hex = raw.substring(i + 1, minOf(i + ESCAPE_LENGTH, raw.length))
            if (hex.length < ESCAPE_LENGTH - 1 || !hex.all { it in "0123456789abcdefABCDEF" }) return null
            bytes.add(hex.toInt(RADIX).toByte())
            i += ESCAPE_LENGTH
        }
        return runCatching { bytes.toByteArray().decodeToString(throwOnInvalidSequence = true) }.getOrNull()
    }
}
