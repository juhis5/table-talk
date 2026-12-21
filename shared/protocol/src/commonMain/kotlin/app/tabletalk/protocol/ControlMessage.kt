package app.tabletalk.protocol

// Values come from docs/PROTOCOL.md.
private const val CONTROL_MARKER = 0x81
private const val TYPE_HELLO = 1
private const val TYPE_WELCOME = 2
private const val MIN_NAME_BYTES = 1
private const val MAX_NAME_BYTES = 32
private const val MAX_ROSTER_ENTRIES = 0xFF
private const val PLACEHOLDER_NAME = "?"

/** One participant in a [ControlMessage.Welcome]: their sender id and the name shown to the others. */
data class RosterEntry(
    val senderId: Int,
    val name: String,
) {
    init {
        require(senderId in 0..MAX_SENDER_ID) { "Sender id $senderId is outside 0..$MAX_SENDER_ID" }
        requireValidName(name)
    }
}

/**
 * A message that sets up a table instead of carrying audio. Its first byte is 0x81, which an audio
 * packet never starts with, so a receiver tells the two apart from that byte alone.
 */
sealed interface ControlMessage {
    /** A guest asks to join as [name], which is 1 to 32 bytes in UTF-8. */
    data class Hello(
        val name: String,
    ) : ControlMessage {
        init {
            requireValidName(name)
        }
    }

    /**
     * The host answers a guest: [guestSenderId] is the guest's own number and [roster] lists everyone
     * at the table, at most 255 participants.
     */
    data class Welcome(
        val guestSenderId: Int,
        val roster: List<RosterEntry>,
    ) : ControlMessage {
        init {
            require(guestSenderId in 0..MAX_SENDER_ID) { "Sender id $guestSenderId is outside 0..$MAX_SENDER_ID" }
            require(roster.size <= MAX_ROSTER_ENTRIES) {
                "Roster of ${roster.size} entries is over $MAX_ROSTER_ENTRIES"
            }
        }
    }

    /** Returns the message as the bytes sent on the wire. */
    fun encode(): ByteArray =
        when (this) {
            is Hello -> {
                val nameBytes = name.encodeToByteArray()
                byteArrayOf(CONTROL_MARKER.toByte(), TYPE_HELLO.toByte(), nameBytes.size.toByte()) + nameBytes
            }

            is Welcome -> {
                // The caller may still hold the list as a MutableList, so check the size again here.
                val roster = roster.toList()
                require(roster.size <= MAX_ROSTER_ENTRIES) {
                    "Roster of ${roster.size} entries is over $MAX_ROSTER_ENTRIES"
                }
                val head =
                    byteArrayOf(
                        CONTROL_MARKER.toByte(),
                        TYPE_WELCOME.toByte(),
                        guestSenderId.toByte(),
                        roster.size.toByte(),
                    )
                val entries =
                    roster.map { entry ->
                        val nameBytes = entry.name.encodeToByteArray()
                        byteArrayOf(entry.senderId.toByte(), nameBytes.size.toByte()) + nameBytes
                    }
                head + entries.flatMap { it.asList() }.toByteArray()
            }
        }

    companion object {
        /** Reads [bytes] as one control message, or says why it can't. Never throws. */
        fun decode(bytes: ByteArray): ControlDecodeResult {
            val reader = Reader(bytes)
            val marker = reader.byte()
            return if (!reader.ok || marker != CONTROL_MARKER) {
                ControlDecodeResult.NotControl
            } else {
                val message =
                    when (reader.byte()) {
                        TYPE_HELLO -> Hello(reader.name())
                        TYPE_WELCOME -> readWelcome(reader)
                        else -> null
                    }
                if (message != null && reader.ok && reader.atEnd()) {
                    ControlDecodeResult.Decoded(message)
                } else {
                    ControlDecodeResult.Malformed
                }
            }
        }

        private fun readWelcome(reader: Reader): Welcome {
            val guestSenderId = reader.byte()
            val roster = List(reader.byte()) { RosterEntry(reader.byte(), reader.name()) }
            return Welcome(guestSenderId, roster)
        }
    }
}

/**
 * Reads bytes in order. Reading past the end or a bad name clears [ok] and gives a placeholder, so a
 * decoder reads straight through and checks [ok] once.
 */
private class Reader(
    private val bytes: ByteArray,
) {
    private var position = 0
    var ok = true
        private set

    fun atEnd(): Boolean = position == bytes.size

    fun byte(): Int {
        val value = if (position < bytes.size) bytes[position].toInt() and BYTE_MASK else null
        position++
        if (value == null) ok = false
        return value ?: 0
    }

    /** A length byte then that many bytes of UTF-8 name; a placeholder if the name is not valid. */
    fun name(): String {
        val length = byte()
        val end = position + length
        val valid = ok && length in MIN_NAME_BYTES..MAX_NAME_BYTES && end <= bytes.size
        val raw = if (valid) bytes.copyOfRange(position, end) else byteArrayOf()
        val name = raw.decodeToString()
        position = end
        val roundTrips = valid && name.encodeToByteArray().contentEquals(raw)
        if (!roundTrips) ok = false
        return if (roundTrips) name else PLACEHOLDER_NAME
    }
}

/** What decoding received bytes gives as a control message: the message, or the reason it can't be read. */
sealed interface ControlDecodeResult {
    /** The bytes were a valid control message. */
    data class Decoded(
        val message: ControlMessage,
    ) : ControlDecodeResult

    /** The first byte isn't the control marker, so these bytes are not a control message (probably audio). */
    data object NotControl : ControlDecodeResult

    /** A control message that is cut short, has an unknown type, or breaks a rule of its type. */
    data object Malformed : ControlDecodeResult
}

private fun requireValidName(name: String) {
    val bytes = runCatching { name.encodeToByteArray(0, name.length, throwOnInvalidSequence = true) }.getOrNull()
    require(bytes != null) { "Name is not valid UTF-16, so it has no UTF-8 form" }
    val size = bytes.size
    require(size in MIN_NAME_BYTES..MAX_NAME_BYTES) {
        "Name of $size bytes is outside $MIN_NAME_BYTES..$MAX_NAME_BYTES"
    }
}
