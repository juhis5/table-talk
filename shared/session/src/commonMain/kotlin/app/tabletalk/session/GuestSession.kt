package app.tabletalk.session

import app.tabletalk.audio.AudioFormat
import app.tabletalk.protocol.ControlDecodeResult
import app.tabletalk.protocol.ControlMessage
import app.tabletalk.protocol.DecodeResult
import app.tabletalk.protocol.Packet
import app.tabletalk.transport.ConnectResult
import app.tabletalk.transport.GuestTransport
import app.tabletalk.transport.Invite
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// docs/PROTOCOL.md, Delivery: every 250 ms.
private const val FRAMES_PER_HELLO_REPEAT = 250 / AudioFormat.FRAME_MILLIS

/**
 * A guest's [Session]: connects to the host that issued [hostInvite] and takes part in its table.
 * Leaving closes [transport], which is how the host learns of it.
 *
 * [scope] does all the work and must run on a single thread; it is the audio-processing thread of
 * ADR 0014. [name] is how the others see this phone.
 */
class GuestSession(
    name: String,
    private val hostInvite: Invite,
    private val transport: GuestTransport,
    audio: SessionAudio,
    scope: CoroutineScope,
) : Session {
    private val lifecycle = SessionLifecycle(scope)
    private val pipeline = AudioPipeline(audio)
    private val hello = ControlMessage.Hello(wireName(name)).encode()
    private var ownId: Int? = null
    private var frames = 0

    override val state: StateFlow<SessionState> = lifecycle.state

    override val invite: StateFlow<Invite?> = MutableStateFlow<Invite?>(null).asStateFlow()

    override val stats: StateFlow<LinkStats> = pipeline.stats

    override fun start() = lifecycle.start(::runSeat, ::release)

    override fun leave() = lifecycle.leave()

    private suspend fun runSeat(): String {
        when (val result = transport.connect(hostInvite)) {
            ConnectResult.Connected -> Unit
            is ConnectResult.Failed -> return result.reason
        }
        transport.send(hello)
        runLink(transport.received, ::onFrame, ::receive)
        // UDP connects without an answer, so a host that isn't there shows only here.
        return if (ownId == null) "The host never answered" else "Lost the connection to the host"
    }

    private fun onFrame() {
        if (++frames == FRAMES_PER_HELLO_REPEAT) {
            frames = 0
            if (ownId == null) transport.send(hello)
        }
        pipeline.tick(transport::send)
    }

    private fun release() {
        releaseAll(pipeline::close, transport::close)
    }

    private fun receive(bytes: ByteArray) {
        when (val decoded = ControlMessage.decode(bytes)) {
            ControlDecodeResult.NotControl -> receiveAudio(bytes)
            is ControlDecodeResult.Decoded -> (decoded.message as? ControlMessage.Welcome)?.let(::seated)
            ControlDecodeResult.Malformed -> Unit
        }
    }

    private fun receiveAudio(bytes: ByteArray) {
        (Packet.decode(bytes) as? DecodeResult.Decoded)?.let { pipeline.incoming.add(it.packet) }
    }

    // Welcomes carry no revision, so each one is applied; a stale one is put right by the next repeat.
    // The host never moves a seated guest and always lists it, so any other welcome is not for this seat.
    private fun seated(welcome: ControlMessage.Welcome) {
        val id = welcome.guestSenderId
        val state = activeState(id, welcome.roster)
        if ((ownId != null && ownId != id) || state.ownId !in state.roster) return
        ownId = id
        pipeline.start(id)
        // Only voices the roster shows are mixed, so nobody unlisted can be heard.
        pipeline.incoming.keep(
            state.roster.participants
                .map { it.id.value.toInt() }
                .toSet() - id,
        )
        lifecycle.activate(state)
    }
}
