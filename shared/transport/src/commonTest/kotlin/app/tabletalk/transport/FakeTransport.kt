package app.tabletalk.transport

import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * An in-memory link joining one fake host to any number of fake guests. A guest reaches the host
 * only with an invite that matches the one the host issued, field by field, the way a real guest
 * must name the right network, password and address.
 */
class FakeTransportNetwork {
    internal var host: FakeHostTransport? = null
        private set
    private var nextLink = 1

    /** A host whose [HostTransport.open] issues [invite]. */
    fun host(invite: Invite = DEFAULT_INVITE): FakeHostTransport = FakeHostTransport(this, invite).also { host = it }

    fun guest(): FakeGuestTransport = FakeGuestTransport(this)

    internal fun newLink() = GuestLink(nextLink++)

    private companion object {
        val DEFAULT_INVITE = Invite.WifiAware("fake-table")
    }
}

class FakeHostTransport internal constructor(
    private val network: FakeTransportNetwork,
    private val invite: Invite,
) : HostTransport {
    private val _guests = MutableStateFlow<Set<GuestLink>>(emptySet())
    private val inbox = Channel<Datagram>(Channel.UNLIMITED)
    private val toGuest = mutableMapOf<GuestLink, Channel<ByteArray>>()

    /** The invite guests can use, once [open] has run. */
    internal var issued: Invite? = null
        private set

    override val guests: StateFlow<Set<GuestLink>> = _guests
    override val received: Flow<Datagram> = inbox.receiveAsFlow()

    override suspend fun open(): Invite = invite.also { issued = it }

    override fun send(
        to: GuestLink,
        bytes: ByteArray,
    ) {
        toGuest[to]?.trySend(bytes)
    }

    override fun close() {
        issued = null
        _guests.value = emptySet()
        toGuest.values.forEach { it.close() }
        toGuest.clear()
        inbox.close()
    }

    internal fun attach(): Pair<GuestLink, Channel<ByteArray>> {
        val link = network.newLink()
        val channel = Channel<ByteArray>(Channel.UNLIMITED)
        toGuest[link] = channel
        _guests.value += link
        return link to channel
    }

    internal fun detach(link: GuestLink) {
        toGuest.remove(link)?.close()
        _guests.value -= link
    }

    internal fun deliver(
        from: GuestLink,
        bytes: ByteArray,
    ) {
        if (from in toGuest) inbox.trySend(Datagram(from, bytes))
    }
}

@OptIn(ExperimentalCoroutinesApi::class, DelicateCoroutinesApi::class)
class FakeGuestTransport internal constructor(
    private val network: FakeTransportNetwork,
) : GuestTransport {
    private var link: GuestLink? = null
    private var inbox = Channel<ByteArray>(Channel.UNLIMITED)

    /** Whether any bytes from the host are waiting to be collected from [received]. */
    val hasPending: Boolean get() = !inbox.isClosedForReceive && !inbox.isEmpty

    override val received: Flow<ByteArray> get() = inbox.receiveAsFlow()

    override suspend fun connect(invite: Invite): ConnectResult {
        val issued = network.host?.issued
        val failure = if (issued == null) "no open host" else mismatch(issued, invite)
        if (failure != null) return ConnectResult.Failed(failure)
        link?.let { network.host?.detach(it) }
        val (assigned, channel) = checkNotNull(network.host).attach()
        link = assigned
        inbox = channel
        return ConnectResult.Connected
    }

    override fun send(bytes: ByteArray) {
        val from = link ?: return
        network.host?.deliver(from, bytes)
    }

    override fun close() {
        link?.let { network.host?.detach(it) }
        link = null
        inbox.close()
    }
}

/** Why [invite] doesn't reach the host that issued [issued], or null when it does. */
private fun mismatch(
    issued: Invite,
    invite: Invite,
): String? =
    when {
        issued is Invite.Hotspot && invite is Invite.Hotspot -> {
            hotspotMismatch(issued, invite)
        }

        issued is Invite.WifiAware && invite is Invite.WifiAware -> {
            serviceMismatch(issued.serviceName, invite.serviceName)
        }

        issued is Invite.PeerToPeer && invite is Invite.PeerToPeer -> {
            serviceMismatch(issued.serviceName, invite.serviceName)
        }

        else -> {
            "host is on another transport"
        }
    }

private fun serviceMismatch(
    issued: String,
    asked: String,
): String? = if (asked == issued) null else "no service $asked"

private fun hotspotMismatch(
    issued: Invite.Hotspot,
    invite: Invite.Hotspot,
): String? =
    when {
        invite.ssid != issued.ssid -> {
            "no network ${invite.ssid}"
        }

        invite.password != issued.password -> {
            "wrong password"
        }

        invite.hostAddress != issued.hostAddress || invite.port != issued.port -> {
            "no host at ${invite.hostAddress}:${invite.port}"
        }

        else -> {
            null
        }
    }
