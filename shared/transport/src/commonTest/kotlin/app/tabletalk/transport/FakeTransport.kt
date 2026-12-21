package app.tabletalk.transport

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow

/** An in-memory link joining one fake host to any number of fake guests. */
class FakeTransportNetwork {
    internal var invite: Invite? = null
    internal var host: FakeHostTransport? = null
    private var nextLink = 1

    fun host(): FakeHostTransport = FakeHostTransport(this).also { host = it }

    fun guest(): FakeGuestTransport = FakeGuestTransport(this)

    internal fun newLink() = GuestLink(nextLink++)
}

class FakeHostTransport internal constructor(
    private val network: FakeTransportNetwork,
) : HostTransport {
    private val _guests = MutableStateFlow<Set<GuestLink>>(emptySet())
    private val inbox = Channel<Datagram>(Channel.UNLIMITED)
    internal val toGuest = mutableMapOf<GuestLink, Channel<ByteArray>>()

    override val guests: StateFlow<Set<GuestLink>> = _guests
    override val received: Flow<Datagram> = inbox.receiveAsFlow()

    override suspend fun open(): Invite = Invite.WifiAware("fake-table").also { network.invite = it }

    override fun send(
        to: GuestLink,
        bytes: ByteArray,
    ) {
        toGuest[to]?.trySend(bytes)
    }

    override fun close() {
        _guests.value = emptySet()
        toGuest.clear()
    }

    internal fun attach(): Pair<GuestLink, Channel<ByteArray>> {
        val link = network.newLink()
        val channel = Channel<ByteArray>(Channel.UNLIMITED)
        toGuest[link] = channel
        _guests.value += link
        return link to channel
    }

    internal fun detach(link: GuestLink) {
        toGuest.remove(link)
        _guests.value -= link
    }

    internal fun deliver(
        from: GuestLink,
        bytes: ByteArray,
    ) {
        inbox.trySend(Datagram(from, bytes))
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class FakeGuestTransport internal constructor(
    private val network: FakeTransportNetwork,
) : GuestTransport {
    private var link: GuestLink? = null
    private var inbox = Channel<ByteArray>(Channel.UNLIMITED)

    /** Whether any bytes from the host are waiting to be collected from [received]. */
    val hasPending: Boolean get() = !inbox.isEmpty

    override val received: Flow<ByteArray> get() = inbox.receiveAsFlow()

    override suspend fun connect(invite: Invite): ConnectResult {
        val host = network.host
        if (host == null || invite != network.invite) return ConnectResult.Failed("unknown invite")
        val (assigned, channel) = host.attach()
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
    }
}
