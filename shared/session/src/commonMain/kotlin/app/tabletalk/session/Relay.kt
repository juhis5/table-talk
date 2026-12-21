package app.tabletalk.session

import app.tabletalk.protocol.DecodeResult
import app.tabletalk.protocol.Packet
import app.tabletalk.transport.Datagram
import app.tabletalk.transport.GuestLink
import app.tabletalk.transport.HostTransport

/**
 * The host's **Relay** (ADR 0018): forwards each guest's packet, byte for byte, to every other
 * seated guest. It reads only the header's sender id, to check who sent the packet, and never
 * touches the Opus payload.
 *
 * The roster of seated guests maps each protocol sender id to the [GuestLink] it was given. Not thread-safe.
 */
class Relay(
    private val transport: HostTransport,
) {
    private val seated = mutableMapOf<Int, GuestLink>()

    /** Seats the guest on [link] under [senderId], replacing whoever held that id. */
    fun seat(
        senderId: Int,
        link: GuestLink,
    ) {
        seated[senderId] = link
    }

    /** Removes the guest with [senderId] from the roster. Does nothing when nobody holds it. */
    fun unseat(senderId: Int) {
        seated.remove(senderId)
    }

    /**
     * Sends the bytes of [datagram], unmodified, to every seated guest except its sender. Drops it when
     * the bytes don't decode, when the sender id isn't seated, or when that id is seated on another
     * link, which is a spoofed or stale sender id.
     */
    fun relay(datagram: Datagram) {
        val decoded = Packet.decode(datagram.bytes) as? DecodeResult.Decoded ?: return
        val sender = seated[decoded.packet.header.senderId]
        if (sender != datagram.from) return
        seated.values
            .filter { it != sender }
            .forEach { transport.send(it, datagram.bytes) }
    }
}
