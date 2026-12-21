package app.tabletalk.transport

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** The host's side of the link (ADR 0018). Moves opaque bytes; never decodes **Packets**. */
interface HostTransport : AutoCloseable {
    /** Starts the link, such as a hotspot and a socket, and returns what guests need to join it. */
    suspend fun open(): Invite

    /** The guests connected now. A guest that disconnects leaves the set. */
    val guests: StateFlow<Set<GuestLink>>

    /** Bytes from every guest, each tagged with the guest it came from. */
    val received: Flow<Datagram>

    /** Sends [bytes] to [to] only. */
    fun send(
        to: GuestLink,
        bytes: ByteArray,
    )
}
