package app.tabletalk.transport

import kotlinx.coroutines.flow.Flow

sealed interface ConnectResult {
    data object Connected : ConnectResult

    data class Failed(
        val reason: String,
    ) : ConnectResult
}

/** A guest's side of the link (ADR 0018). Moves opaque bytes; never decodes **Packets**. */
interface GuestTransport : AutoCloseable {
    /**
     * Joins the host that issued [invite]. May suspend while the system shows a pairing sheet, such
     * as the Wi-Fi Aware one.
     */
    suspend fun connect(invite: Invite): ConnectResult

    /** Bytes from the host. */
    val received: Flow<ByteArray>

    /** Sends [bytes] to the host. */
    fun send(bytes: ByteArray)
}
