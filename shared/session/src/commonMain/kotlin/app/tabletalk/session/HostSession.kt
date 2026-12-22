package app.tabletalk.session

import app.tabletalk.audio.AudioFormat
import app.tabletalk.protocol.ControlDecodeResult
import app.tabletalk.protocol.ControlMessage
import app.tabletalk.protocol.DecodeResult
import app.tabletalk.protocol.Packet
import app.tabletalk.transport.Datagram
import app.tabletalk.transport.GuestLink
import app.tabletalk.transport.HostTransport
import app.tabletalk.transport.Invite
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// docs/PROTOCOL.md, Delivery: every second.
private const val FRAMES_PER_WELCOME_REPEAT = 1000 / AudioFormat.FRAME_MILLIS

/**
 * The host's [Session]: opens the table, seats guests, relays their audio and mixes it for itself.
 *
 * [scope] does all the work and must run on a single thread; it is the audio-processing thread of
 * ADR 0014. [name] is how the others see this phone.
 */
class HostSession(
    name: String,
    private val transport: HostTransport,
    audio: SessionAudio,
    scope: CoroutineScope,
) : Session {
    private val lifecycle = SessionLifecycle(scope)
    private val pipeline = AudioPipeline(audio)
    private val relay = Relay(transport)
    private val seats = Seats(wireName(name), relay, transport)
    private var frames = 0
    private val mutableInvite = MutableStateFlow<Invite?>(null)

    /** What guests need to join, while the table is open. */
    val invite: StateFlow<Invite?> = mutableInvite.asStateFlow()

    override val state: StateFlow<SessionState> = lifecycle.state

    override fun start() = lifecycle.start(::runTable, ::release)

    override fun leave() = lifecycle.leave()

    private suspend fun runTable(): String {
        mutableInvite.value = transport.open()
        pipeline.start(HOST_SENDER_ID)
        rosterChanged()
        runLink(transport.received, ::onFrame, ::receive)
        return "The table's connection was lost"
    }

    private fun onFrame() {
        // Polled, so leavers need no collector of their own and are gone within a frame.
        if (seats.keepOnly(transport.guests.value)) rosterChanged()
        if (++frames == FRAMES_PER_WELCOME_REPEAT) {
            frames = 0
            seats.welcomeAll()
        }
        pipeline.tick(seats::sendToAll)
    }

    private fun release() {
        mutableInvite.value = null
        // The link closes even when releasing the audio throws.
        try {
            pipeline.close()
        } finally {
            transport.close()
        }
    }

    private fun receive(datagram: Datagram) {
        when (val decoded = ControlMessage.decode(datagram.bytes)) {
            ControlDecodeResult.NotControl -> receiveAudio(datagram)
            is ControlDecodeResult.Decoded -> receiveControl(datagram.from, decoded.message)
            ControlDecodeResult.Malformed -> Unit
        }
    }

    private fun receiveAudio(datagram: Datagram) {
        relay.relay(datagram)
        val packet = (Packet.decode(datagram.bytes) as? DecodeResult.Decoded)?.packet ?: return
        if (packet.header.senderId == seats.senderId(datagram.from)) pipeline.incoming.add(packet)
    }

    private fun receiveControl(
        from: GuestLink,
        message: ControlMessage,
    ) {
        // A hello can arrive after its link has gone; seating it would leave a ghost at the table.
        if (message !is ControlMessage.Hello || from !in transport.guests.value) return
        if (seats.senderId(from) != null) {
            seats.welcome(from)
        } else if (message.name.isNotBlank() && seats.seat(from, message.name)) {
            rosterChanged()
        }
    }

    private fun rosterChanged() {
        val entries = seats.entries
        pipeline.incoming.keep(entries.map { it.senderId }.toSet())
        lifecycle.activate(activeState(HOST_SENDER_ID, entries))
        seats.welcomeAll()
    }
}
