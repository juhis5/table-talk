package app.tabletalk.protocol

// Values come from docs/PROTOCOL.md.
private const val VERSION = 1
private const val HEADER_SIZE_BYTES = 9
private const val VERSION_OFFSET = 0
private const val FLAGS_OFFSET = 1
private const val SENDER_ID_OFFSET = 2
private const val SEQUENCE_NUMBER_OFFSET = 3
private const val TIMESTAMP_OFFSET = 5
private const val MAX_FLAGS = 0xFF
internal const val MAX_SENDER_ID = 0xFF
private const val MAX_SEQUENCE_NUMBER = 0xFFFF
private const val MAX_TIMESTAMP_SAMPLES = 0xFFFFFFFFL
internal const val BYTE_MASK = 0xFF
private const val BITS_PER_BYTE = 8

/**
 * The 9-byte header of a version 1 packet, big-endian on the wire.
 *
 * [senderId] is the sender's number at the table, assigned by the host. [sequenceNumber] grows by
 * one per packet from a sender and wraps from 65535 to 0. [timestampSamples] is the frame's position on
 * the sender's audio clock in 48 kHz samples and wraps at 2^32. [flags] is a byte of bits with none
 * defined yet: senders write 0 and decoding keeps whatever arrives, so a later build can define a bit
 * without a new version.
 */
data class PacketHeader(
    val senderId: Int,
    val sequenceNumber: Int,
    val timestampSamples: Long,
    val flags: Int = 0,
) {
    init {
        require(flags in 0..MAX_FLAGS) { "Flags $flags is outside 0..$MAX_FLAGS" }
        require(senderId in 0..MAX_SENDER_ID) { "Sender id $senderId is outside 0..$MAX_SENDER_ID" }
        require(sequenceNumber in 0..MAX_SEQUENCE_NUMBER) {
            "Sequence number $sequenceNumber is outside 0..$MAX_SEQUENCE_NUMBER"
        }
        require(timestampSamples in 0..MAX_TIMESTAMP_SAMPLES) {
            "Timestamp samples $timestampSamples is outside 0..$MAX_TIMESTAMP_SAMPLES"
        }
    }
}

/** A packet: a [header] followed by [payload], one Opus frame. */
class Packet(
    val header: PacketHeader,
    val payload: ByteArray,
) {
    /** Returns the header and payload as the bytes sent on the wire. */
    fun encode(): ByteArray {
        val bytes = ByteArray(HEADER_SIZE_BYTES + payload.size)
        bytes[VERSION_OFFSET] = VERSION.toByte()
        bytes[FLAGS_OFFSET] = header.flags.toByte()
        bytes[SENDER_ID_OFFSET] = header.senderId.toByte()
        putBigEndian(bytes, offset = SEQUENCE_NUMBER_OFFSET, value = header.sequenceNumber.toLong(), size = 2)
        putBigEndian(bytes, offset = TIMESTAMP_OFFSET, value = header.timestampSamples, size = 4)
        payload.copyInto(bytes, destinationOffset = HEADER_SIZE_BYTES)
        return bytes
    }

    companion object {
        /** Reads [bytes] as one packet, or says why it can't. */
        fun decode(bytes: ByteArray): DecodeResult {
            if (bytes.size < HEADER_SIZE_BYTES) return DecodeResult.TooShort
            val version = bytes[VERSION_OFFSET].toInt() and BYTE_MASK
            return if (version == VERSION) DecodeResult.Decoded(readV1(bytes)) else DecodeResult.UnknownVersion(version)
        }

        private fun readV1(bytes: ByteArray): Packet {
            val header =
                PacketHeader(
                    flags = bytes[FLAGS_OFFSET].toInt() and BYTE_MASK,
                    senderId = bytes[SENDER_ID_OFFSET].toInt() and BYTE_MASK,
                    sequenceNumber = readBigEndian(bytes, offset = SEQUENCE_NUMBER_OFFSET, size = 2).toInt(),
                    timestampSamples = readBigEndian(bytes, offset = TIMESTAMP_OFFSET, size = 4),
                )
            return Packet(header, bytes.copyOfRange(HEADER_SIZE_BYTES, bytes.size))
        }
    }
}

/** What decoding received bytes gives: a packet, or the reason it can't be read. */
sealed interface DecodeResult {
    /** The bytes were a valid packet. */
    data class Decoded(
        val packet: Packet,
    ) : DecodeResult

    /** Fewer bytes than a header. */
    data object TooShort : DecodeResult

    /** A version byte this build doesn't read. */
    data class UnknownVersion(
        val version: Int,
    ) : DecodeResult
}

private fun putBigEndian(
    bytes: ByteArray,
    offset: Int,
    value: Long,
    size: Int,
) {
    for (i in 0 until size) {
        val shift = (size - 1 - i) * BITS_PER_BYTE
        bytes[offset + i] = (value shr shift).toByte()
    }
}

private fun readBigEndian(
    bytes: ByteArray,
    offset: Int,
    size: Int,
): Long {
    var value = 0L
    for (i in 0 until size) {
        value = (value shl BITS_PER_BYTE) or (bytes[offset + i].toLong() and BYTE_MASK.toLong())
    }
    return value
}
