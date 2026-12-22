package app.tabletalk.transport

import kotlinx.coroutines.flow.Flow

/** What [GuestTransport.connect] gave. */
sealed interface ConnectResult {
    /** The link to the host is up; collect [GuestTransport.received] now. */
    data object Connected : ConnectResult

    /** The host couldn't be reached. [reason] is for logs and the debug overlay, not for branching. */
    data class Failed(
        val reason: String,
    ) : ConnectResult
}

/** A guest's side of the link (ADR 0018). Moves opaque bytes; never decodes **Packets**. */
interface GuestTransport : AutoCloseable {
    /**
     * Joins the host that issued [invite]. May suspend while the system shows a pairing sheet, such
     * as the Wi-Fi Aware one. After the link is lost it may be called again with the same invite to
     * reconnect over the same transport.
     */
    suspend fun connect(invite: Invite): ConnectResult

    /**
     * Bytes from the host, for the current connection: collect it after [connect] returns
     * [ConnectResult.Connected]. It completes when the link is lost or [close] is called, which is
     * how a guest learns the host is gone.
     */
    val received: Flow<ByteArray>

    /** Sends [bytes] to the host. Does nothing when not connected. */
    fun send(bytes: ByteArray)
}
