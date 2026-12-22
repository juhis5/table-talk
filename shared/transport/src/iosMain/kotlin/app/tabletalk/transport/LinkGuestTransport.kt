package app.tabletalk.transport

import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlin.concurrent.Volatile

// As many as the Android host buffers: over half a second of one voice.
private const val BUFFERED_DATAGRAMS = 64

/** A [GuestTransport] over a [DatagramLink], for hotspot invites. Use it from one thread. */
@OptIn(ExperimentalForeignApi::class)
class LinkGuestTransport(
    private val link: DatagramLink,
) : GuestTransport {
    private var current: Connection? = null

    override val received: Flow<ByteArray>
        get() = current?.datagrams?.receiveAsFlow() ?: emptyFlow()

    override suspend fun connect(invite: Invite): ConnectResult {
        if (invite !is Invite.Hotspot) return ConnectResult.Failed("Not a hotspot invite")
        current?.end("Replaced by a new connection")
        val connection = Connection()
        current = connection
        link.connect(invite, connection)
        return try {
            connection.result.await()
        } catch (cancellation: CancellationException) {
            if (current === connection) close()
            throw cancellation
        }
    }

    override fun send(bytes: ByteArray) {
        if (current?.isUp != true || bytes.isEmpty()) return
        bytes.usePinned { link.send(it.addressOf(0), bytes.size) }
    }

    override fun close() {
        current?.end("Closed")
        link.close()
    }

    // One per connect, so a late callback from an earlier one only touches what nobody reads.
    private class Connection : DatagramLinkListener {
        val result = CompletableDeferred<ConnectResult>()
        val datagrams = Channel<ByteArray>(BUFFERED_DATAGRAMS, BufferOverflow.DROP_OLDEST)

        @Volatile
        var isUp = false
            private set

        override fun onConnected() {
            isUp = true
            result.complete(ConnectResult.Connected)
        }

        override fun onReceived(
            bytes: CPointer<ByteVar>,
            count: Int,
        ) {
            datagrams.trySend(bytes.readBytes(count))
        }

        override fun onLost(reason: String) = end(reason)

        fun end(reason: String) {
            isUp = false
            result.complete(ConnectResult.Failed(reason))
            datagrams.close()
        }
    }
}
