package app.tabletalk.session

import app.tabletalk.protocol.ControlMessage
import app.tabletalk.protocol.MAX_SENDER_ID
import app.tabletalk.protocol.RosterEntry
import app.tabletalk.roster.Roster
import app.tabletalk.transport.GuestLink
import app.tabletalk.transport.HostTransport

internal const val HOST_SENDER_ID = 0

/** Who the host has seated and under which sender id, and what it sends them. Keeps [relay] in step. */
internal class Seats(
    private val hostName: String,
    private val relay: Relay,
    private val transport: HostTransport,
) {
    private val guests = LinkedHashMap<GuestLink, RosterEntry>()
    private var lastSenderId = HOST_SENDER_ID

    /** The host first, then the guests in the order they were seated. */
    val entries: List<RosterEntry>
        get() = listOf(RosterEntry(HOST_SENDER_ID, hostName)) + guests.values

    fun senderId(link: GuestLink): Int? = guests[link]?.senderId

    /** Seats the guest on [link]; false when every seat is taken. */
    fun seat(
        link: GuestLink,
        name: String,
    ): Boolean {
        if (entries.size >= Roster.DEFAULT_LIMIT) return false
        // Counting on from the last id keeps a leaver's late packets from matching the next guest.
        val senderId =
            generateSequence(lastSenderId) { it % MAX_SENDER_ID + 1 }
                .drop(1)
                .first { id -> guests.values.none { it.senderId == id } }
        lastSenderId = senderId
        guests[link] = RosterEntry(senderId, name)
        relay.seat(senderId, link)
        return true
    }

    /** Unseats every guest whose link is not in [connected]; false when nobody left. */
    fun keepOnly(connected: Set<GuestLink>): Boolean {
        val gone = guests.keys - connected
        gone.forEach {
            guests.remove(it)
            relay.unseat(it)
        }
        return gone.isNotEmpty()
    }

    /** Sends the guest on [link] its welcome; does nothing when it isn't seated. */
    fun welcome(link: GuestLink) {
        val senderId = senderId(link) ?: return
        transport.send(link, ControlMessage.Welcome(senderId, entries).encode())
    }

    fun welcomeAll() = toEveryGuest(::welcome)

    fun sendToAll(bytes: ByteArray) = toEveryGuest { transport.send(it, bytes) }

    private fun toEveryGuest(action: (GuestLink) -> Unit) = guests.keys.forEach(action)
}
