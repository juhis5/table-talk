package app.tabletalk.table

import app.tabletalk.audio.AudioCapture
import app.tabletalk.audio.AudioOutput
import app.tabletalk.session.SessionState
import app.tabletalk.transport.DatagramLink
import app.tabletalk.transport.DatagramLinkListener
import app.tabletalk.transport.Invite
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalForeignApi::class)
class HotspotGuestSessionTest {
    private class UnreachableLink : DatagramLink {
        val connectedTo = CompletableDeferred<Invite.Hotspot>()

        override fun connect(
            invite: Invite.Hotspot,
            listener: DatagramLinkListener,
        ) {
            connectedTo.complete(invite)
            listener.onLost("unreachable")
        }

        override fun send(
            bytes: CPointer<ByteVar>,
            count: Int,
        ) = Unit

        override fun close() = Unit
    }

    private class SilentCapture : AudioCapture {
        override fun start() = Unit

        override fun stop() = Unit

        override fun read(pcm: ShortArray) = false
    }

    private class SilentOutput : AudioOutput {
        override val bufferedSamples = 0

        override fun start() = Unit

        override fun stop() = Unit

        override fun write(pcm: ShortArray) = true
    }

    @Test
    fun connectsOverTheLinkToTheInvitedHost() {
        val invite = Invite.Hotspot("Table 1", "secret", "192.168.49.1", 47_000)
        val link = UnreachableLink()
        val session = hotspotGuestSession("Ana", invite, link, SilentCapture(), SilentOutput())

        session.start()

        // Real time: the session runs on its own thread.
        runBlocking {
            withTimeout(5_000) {
                assertEquals(invite, link.connectedTo.await())
                val ended = session.state.first { it is SessionState.Ended }
                assertEquals(SessionState.Ended("Couldn't reach the host"), ended)
            }
        }
    }
}
