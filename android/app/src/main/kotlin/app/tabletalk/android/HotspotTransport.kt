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

// The address usually appears right after the hotspot starts. After 1 s (10 x 100 ms) an address the
// phone already had will do, and after 5 s open() gives up.
private const val ADDRESS_POLL_MS = 100L
private const val POLLS_FOR_NEW_ADDRESS = 10
private const val ADDRESS_POLLS = 50

private const val STOPPED = "The hotspot stopped"

/**
 * A table hosted over this phone's LocalOnlyHotspot, with UDP to the guests (ADR 0018).
 *
 * Single use: once closed, or once [open] has failed, host again with a new one. [open] needs the
 * nearby-devices permission (location before Android 13, with location turned on).
 */
internal class HotspotTransport(
    private val hotspot: Hotspot,
    private val watchAddresses: () -> HostAddresses,
    private val udp: UdpHost,
    private val pollMs: Long = ADDRESS_POLL_MS,
    private val listenOn: (InetAddress) -> Int = udp::open,
) : HostTransport {
    constructor(context: Context) : this(
        LocalOnlyHotspot(context),
        { NonClientAddresses(context) },
        UdpHost(SystemClock::elapsedRealtime),
    )

    private val started = CompletableDeferred<HotspotLease>()

    // Guards the two below: the hotspot's callbacks and close() come from different threads.
    private val lock = Any()
    private var lease: HotspotLease? = null
    private var isClosed = false

    override val guests: StateFlow<Set<GuestLink>> = udp.guests

    override val received: Flow<Datagram> = udp.received

    private val listener =
        object : HotspotListener {
            override fun onStarted(lease: HotspotLease) = keep(lease)

            override fun onFailed(reason: String) {
                started.completeExceptionally(IOException(reason))
                // Android also reports a running hotspot lost to tethering this way.
                close()
            }

            override fun onStopped() = close()
        }

    override suspend fun open(): Invite {
        var isOpen = false
        try {
            if (synchronized(lock) { isClosed }) throw IOException("The connection is already closed")
            val (credentials, address) = watchAddresses().use { startHotspot(it) }
            // Only the hotspot's address, so nobody on another network this phone is on can take a seat.
            val port = listenOn(address)
            val invite = Invite.Hotspot(credentials.ssid, credentials.password, address.hostAddress.orEmpty(), port)
            // The hotspot can stop while the socket opens.
            isOpen = synchronized(lock) { !isClosed }
            if (!isOpen) throw IOException(STOPPED)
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
        synchronized(lock) {
            isClosed = true
            lease?.close()
            lease = null
        }
        started.completeExceptionally(IOException(STOPPED))
        udp.close()
    }

    // A hotspot can start after open() was cancelled; it must not stay up.
    private fun keep(running: HotspotLease) {
        synchronized(lock) {
            if (isClosed) return running.close()
            lease = running
        }
        started.complete(running)
    }

    private suspend fun startHotspot(addresses: HostAddresses): Pair<HotspotCredentials, InetAddress> {
        val before = addresses.current()
        hotspot.start(listener)
        return started.await().credentials to awaitAddress(addresses, before)
    }

    private suspend fun awaitAddress(
        addresses: HostAddresses,
        before: Set<InetAddress>,
    ): InetAddress {
        repeat(ADDRESS_POLLS) { poll ->
            if (synchronized(lock) { isClosed }) throw IOException(STOPPED)
            val allowExisting = poll >= POLLS_FOR_NEW_ADDRESS
            chooseHotspotAddress(before, addresses.current(), allowExisting)?.let { return it }
            delay(pollMs)
        }
        throw IOException("The hotspot started but has no network address")
    }
}
