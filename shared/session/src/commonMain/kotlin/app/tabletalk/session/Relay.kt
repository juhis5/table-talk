package app.tabletalk.session

import app.tabletalk.protocol.HeaderResult
import app.tabletalk.protocol.MAX_SENDER_ID
import app.tabletalk.protocol.Packet
import app.tabletalk.transport.Datagram
import app.tabletalk.transport.GuestLink
import app.tabletalk.transport.HostTransport

/**
 * The host's **Relay** (ADR 0018): forwards each guest's packet, byte for byte, to every other
 * seated guest. It reads only the header, to check who sent the packet, and never touches the
 * Opus payload. Packets of an unknown version are dropped.
 *
 * The seated guests map each protocol sender id to the [GuestLink] it was given. Not thread-safe.
 */
class Relay(
    private val transport: HostTransport,
) {
    private val seated = mutableMapOf<Int, GuestLink>()

    /**
     * Seats the guest on [link] under [senderId], replacing whoever held that id and any id [link]
     * held before, so each link has one id. The id must be in 0..[MAX_SENDER_ID], the range the
     * protocol carries.
     */
    fun seat(
        senderId: Int,
        link: GuestLink,
    ) {
        require(senderId in 0..MAX_SENDER_ID) { "Sender id $senderId is outside 0..$MAX_SENDER_ID" }
        seated.values.remove(link)
        seated[senderId] = link
    }

    /**
     * Removes [link] from the seated guests. Takes the link, not the sender id, so a late cleanup for
     * a guest that left can't unseat a newer guest given the same id. Does nothing when [link] isn't
     * seated.
     */
    fun unseat(link: GuestLink) {
        seated.values.remove(link)
    }

    /**
     * Sends the bytes of [datagram], unmodified, to every seated guest except its sender. Drops it when
     * the bytes don't decode, when the sender id isn't seated, or when that id is seated on another
     * link, which is a spoofed or stale sender id.
     */
    fun relay(datagram: Datagram) {
        val read = Packet.decodeHeader(datagram.bytes) as? HeaderResult.Read ?: return
        val sender = seated[read.header.senderId]
        if (sender != datagram.from) return
        seated.values
            .filter { it != sender }
            .forEach { transport.send(it, datagram.bytes) }
    }
}
