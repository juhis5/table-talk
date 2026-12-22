package app.tabletalk.session

import app.tabletalk.audio.AudioCapture
import app.tabletalk.audio.AudioFormat
import app.tabletalk.audio.AudioOutput
import app.tabletalk.audio.FrameDecoder
import app.tabletalk.audio.FrameEncoder
import app.tabletalk.transport.ConnectResult
import app.tabletalk.transport.Datagram
import app.tabletalk.transport.GuestLink
import app.tabletalk.transport.GuestTransport
import app.tabletalk.transport.HostTransport
import app.tabletalk.transport.Invite
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow

internal val INVITE = Invite.WifiAware("fake-table")

/** The host's end of an in-memory link; [FakeGuest]s attach to it. */
internal class FakeHost : HostTransport {
    override val guests = MutableStateFlow<Set<GuestLink>>(emptySet())
    private val inbox = Channel<Datagram>(Channel.UNLIMITED)
    override val received: Flow<Datagram> = inbox.receiveAsFlow()
    private val outboxes = mutableMapOf<GuestLink, Channel<ByteArray>>()
    private var lastLink = 0
    var isOpen = false
        private set
    var isClosed = false
        private set

    /** Datagrams to a guest that this returns true for are lost. */
    var loses: (ByteArray) -> Boolean = { false }

    var openFailure: Exception? = null

    override suspend fun open(): Invite {
        openFailure?.let { throw it }
        return INVITE.also { isOpen = true }
    }

    override fun send(
        to: GuestLink,
        bytes: ByteArray,
    ) {
        if (!loses(bytes)) outboxes[to]?.trySend(bytes)
    }

    var closeFailure: Exception? = null

    override fun close() {
        closeFailure?.let { throw it }
        isClosed = true
        isOpen = false
        outboxes.values.toList().forEach { it.close() }
        inbox.close()
    }

    fun attach(outbox: Channel<ByteArray>): GuestLink {
        val link = GuestLink(++lastLink)
        outboxes[link] = outbox
        guests.value += link
        return link
    }

    fun detach(link: GuestLink) {
        outboxes.remove(link)
        guests.value -= link
    }

    /** Puts [bytes] in the host's inbox as if they came from [from]. */
    fun deliver(
        from: GuestLink,
        bytes: ByteArray,
    ) {
        inbox.trySend(Datagram(from, bytes))
    }
}

internal class FakeGuest(
    private val host: FakeHost,
) : GuestTransport {
    private val inbox = Channel<ByteArray>(Channel.UNLIMITED)
    override val received: Flow<ByteArray> = inbox.receiveAsFlow()
    val sent = mutableListOf<ByteArray>()
    var link: GuestLink? = null
        private set

    override suspend fun connect(invite: Invite): ConnectResult {
        if (!host.isOpen || invite != INVITE) return ConnectResult.Failed("no host for that invite")
        link = host.attach(inbox)
        return ConnectResult.Connected
    }

    override fun send(bytes: ByteArray) {
        sent += bytes
        link?.let { host.deliver(it, bytes) }
    }

    override fun close() {
        link?.let { host.detach(it) }
        link = null
        inbox.close()
    }
}

internal class FakeMicrophone : AudioCapture {
    val queued = ArrayDeque<Short>()
    var isOn = false
        private set

    override fun start() {
        isOn = true
    }

    override fun stop() {
        queued.clear()
        isOn = false
    }

    override fun read(pcm: ShortArray): Boolean {
        val level = queued.removeFirstOrNull() ?: return false
        pcm.fill(level)
        return true
    }
}

internal class FakeSpeaker : AudioOutput {
    val played = mutableListOf<Int>()
    var isOn = false
        private set
    override val bufferedSamples: Int get() = error("not used by a session")

    override fun start() {
        isOn = true
    }

    override fun stop() {
        isOn = false
    }

    override fun write(pcm: ShortArray): Boolean {
        check(pcm.size == AudioFormat.SAMPLES_PER_FRAME)
        played += pcm[0].toInt()
        return true
    }
}

/**
 * A phone's audio. A frame's sound is one level, so a test can follow it: the encoder writes the
 * first sample as two bytes, the decoder fills a block with it, and concealment fills [CONCEALED].
 */
internal class FakeAudio : FrameEncoder {
    val microphone = FakeMicrophone()
    val speaker = FakeSpeaker()
    val decoders = mutableListOf<FakeDecoder>()
    var isEncoderClosed = false
        private set

    val audio = SessionAudio(microphone, speaker, encoder = this) { FakeDecoder().also { decoders += it } }

    /** Queues [frames] frames of [level] on the microphone. */
    fun speak(
        level: Int,
        frames: Int = 1,
    ) {
        repeat(frames) { microphone.queued.addLast(level.toShort()) }
    }

    /** The voice levels played since the start, silence and concealment left out. */
    fun heard(): Set<Int> = speaker.played.filter { it > 0 }.toSet()

    override fun encode(pcm: ShortArray): ByteArray = byteArrayOf(pcm[0].toByte(), (pcm[0].toInt() shr 8).toByte())

    var encoderCloseFailure: Exception? = null

    override fun close() {
        encoderCloseFailure?.let { throw it }
        isEncoderClosed = true
    }
}

internal const val CONCEALED = -7

internal class FakeDecoder : FrameDecoder {
    var isClosed = false
        private set
    var decoded = 0
        private set

    override fun decode(
        frame: ByteArray,
        pcm: ShortArray,
    ) {
        decoded++
        pcm.fill(((frame[0].toInt() and 0xFF) or (frame[1].toInt() shl 8)).toShort())
    }

    override fun conceal(
        pcm: ShortArray,
        nextFrame: ByteArray?,
    ) {
        pcm.fill(CONCEALED.toShort())
    }

    override fun close() {
        isClosed = true
    }
}
