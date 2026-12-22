package app.tabletalk.android

import app.tabletalk.transport.Datagram
import app.tabletalk.transport.GuestLink
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketAddress
import java.net.SocketTimeoutException

// Well above the largest packet the protocol sends, and under a Wi-Fi frame so nothing fragments.
private const val MAX_DATAGRAM_BYTES = 1400

// UDP has no disconnect. Guests send audio every 10 ms and hello every 250 ms (TAB-42).
private const val SILENCE_LIMIT_MS = 5_000L

// 10 ms frames: room for every guest of a full table to be about 90 ms behind.
private const val BUFFERED_DATAGRAMS = 64

private const val SWEEP_MS = 250

/**
 * The host's UDP socket. A guest is a remote address: it joins [guests] with its first datagram and
 * leaves after 5 s of silence. Single use: once closed it can't be opened again.
 */
internal class UdpHost(
    private val clockMs: () -> Long,
    private val sweepMs: Int = SWEEP_MS,
) : AutoCloseable {
    private class Guest(
        val link: GuestLink,
        var heardAtMs: Long,
    )

    private val scope = CoroutineScope(Dispatchers.IO)
    private val socket = DatagramSocket(null)
    private val incoming = Channel<Datagram>(BUFFERED_DATAGRAMS, BufferOverflow.DROP_OLDEST)

    // Guarded by itself: the receive loop and close() both change it.
    private val seen = HashMap<SocketAddress, Guest>()
    private var lastId = 0

    @Volatile
    private var addresses = emptyMap<GuestLink, SocketAddress>()
    private val mutableGuests = MutableStateFlow(emptySet<GuestLink>())

    val guests: StateFlow<Set<GuestLink>> = mutableGuests.asStateFlow()

    /** The newest datagrams from the guests; completes once closed. */
    val received: Flow<Datagram> = incoming.receiveAsFlow()

    /** Binds a free port on [address] only, starts receiving and returns the port. */
    fun open(address: InetAddress): Int {
        socket.bind(InetSocketAddress(address, 0))
        socket.soTimeout = sweepMs
        val port = socket.localPort
        scope.launch { receiveUntilClosed() }
        return port
    }

    /** Sends [bytes] to [to]; does nothing when it has left. Cheap enough for the audio thread. */
    fun send(
        to: GuestLink,
        bytes: ByteArray,
    ) {
        val address = addresses[to] ?: return
        try {
            socket.send(DatagramPacket(bytes, bytes.size, address))
        } catch (_: IOException) {
            // A lost datagram, which the protocol already tolerates.
        }
    }

    override fun close() {
        synchronized(seen) {
            socket.close()
            seen.clear()
            publish()
        }
        incoming.close()
        scope.cancel()
    }

    private fun receiveUntilClosed() {
        // One byte over the limit, so that a datagram cut off by the buffer shows as too big.
        val packet = DatagramPacket(ByteArray(MAX_DATAGRAM_BYTES + 1), MAX_DATAGRAM_BYTES + 1)
        try {
            while (!socket.isClosed) {
                receiveInto(packet)
                dropSilent()
            }
        } catch (_: IOException) {
            // close() or a dead socket: either way the link is over.
        } finally {
            close()
        }
    }

    private fun receiveInto(packet: DatagramPacket) {
        packet.length = MAX_DATAGRAM_BYTES + 1
        try {
            socket.receive(packet)
        } catch (_: SocketTimeoutException) {
            return
        }
        if (packet.length <= MAX_DATAGRAM_BYTES) {
            val from = hear(packet.socketAddress) ?: return
            incoming.trySend(Datagram(from, packet.data.copyOf(packet.length)))
        }
    }

    private fun hear(address: SocketAddress): GuestLink? =
        synchronized(seen) {
            if (socket.isClosed) return null
            val known = seen[address]
            val guest = known ?: Guest(GuestLink(++lastId), 0).also { seen[address] = it }
            guest.heardAtMs = clockMs()
            if (known == null) publish()
            guest.link
        }

    private fun dropSilent() {
        synchronized(seen) {
            val nowMs = clockMs()
            if (seen.values.removeAll { nowMs - it.heardAtMs >= SILENCE_LIMIT_MS }) publish()
        }
    }

    private fun publish() {
        addresses = seen.entries.associate { (address, guest) -> guest.link to address }
        mutableGuests.value = addresses.keys.toSet()
    }
}
