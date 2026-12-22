package app.tabletalk.transport

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** The host's side of the link (ADR 0018). Moves opaque bytes; never decodes **Packets**. */
interface HostTransport : AutoCloseable {
    /** Starts the link, such as a hotspot and a socket, and returns what guests need to join it. */
    suspend fun open(): Invite

    /** The guests connected now. A guest that disconnects leaves the set; all leave when the link ends. */
    val guests: StateFlow<Set<GuestLink>>

    /**
     * Bytes from every guest, each tagged with the guest it came from. It completes when the host's
     * link is lost, such as the hotspot stopping, or [close] is called.
     */
    val received: Flow<Datagram>

    /** Sends [bytes] to [to] only. Does nothing when [to] is no longer connected. */
    fun send(
        to: GuestLink,
        bytes: ByteArray,
    )
}
