package app.tabletalk.android

import android.content.Context
import android.os.SystemClock
import app.tabletalk.transport.Datagram
import app.tabletalk.transport.GuestLink
import app.tabletalk.transport.HostTransport
import app.tabletalk.transport.Invite
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import java.io.IOException
import java.net.InetAddress

// The address usually appears right after the hotspot starts; give up after 5 s (50 x 100 ms).
private const val ADDRESS_POLL_MS = 100L
private const val ADDRESS_POLLS = 50

/**
 * A table hosted over this phone's LocalOnlyHotspot, with UDP to the guests (ADR 0018).
 *
 * Single use: once closed, or once [open] has failed, host again with a new one. [open] needs the
 * nearby-devices permission (location before Android 13, with location turned on).
 */
internal class HotspotTransport(
    private val hotspot: Hotspot,
    private val localAddresses: () -> Set<InetAddress>,
    private val udp: UdpHost,
    private val pollMs: Long = ADDRESS_POLL_MS,
    private val polls: Int = ADDRESS_POLLS,
    private val listenOn: (InetAddress) -> Int = udp::open,
) : HostTransport {
    constructor(context: Context) : this(
        LocalOnlyHotspot(context),
        ::localAddresses,
        UdpHost(SystemClock::elapsedRealtime),
    )

    private val started = CompletableDeferred<HotspotLease>()

    // Guarded by started: the hotspot's callbacks and close() come from different threads.
    private var lease: HotspotLease? = null
    private var isClosed = false

    override val guests: StateFlow<Set<GuestLink>> = udp.guests

    override val received: Flow<Datagram> = udp.received

    private val listener =
        object : HotspotListener {
            override fun onStarted(lease: HotspotLease) = keep(lease)

            override fun onFailed(reason: String) {
                started.completeExceptionally(IOException(reason))
            }

            override fun onStopped() = close()
        }

    override suspend fun open(): Invite {
        var isOpen = false
        try {
            if (synchronized(started) { isClosed }) throw IOException("The connection is already closed")
            val before = localAddresses()
            hotspot.start(listener)
            val running = started.await()
            val address = awaitAddress(before)
            // Only the hotspot's address, so nobody on another network this phone is on can take a seat.
            val port = listenOn(address)
            val invite = Invite.Hotspot(running.ssid, running.password, address.hostAddress.orEmpty(), port)
            isOpen = true
            return invite
        } finally {
            if (!isOpen) close()
        }
    }

    override fun send(
        to: GuestLink,
        bytes: ByteArray,
    ) = udp.send(to, bytes)

    override fun close() {
        synchronized(started) {
            isClosed = true
            lease?.close()
            lease = null
        }
        started.completeExceptionally(IOException("The hotspot stopped"))
        udp.close()
    }

    // A hotspot can start after open() was cancelled; it must not stay up.
    private fun keep(running: HotspotLease) {
        synchronized(started) {
            if (isClosed) return running.close()
            lease = running
        }
        started.complete(running)
    }

    private suspend fun awaitAddress(before: Set<InetAddress>): InetAddress {
        repeat(polls) {
            chooseHotspotAddress(before, localAddresses())?.let { return it }
            delay(pollMs)
        }
        throw IOException("The hotspot started but has no network address")
    }
}
