package app.tabletalk.transport

import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs

private val HOTSPOT = Invite.Hotspot(ssid = "table", password = "secret", hostAddress = "192.168.49.1", port = 4000)

@OptIn(ExperimentalForeignApi::class)
private class FakeDatagramLink : DatagramLink {
    val listeners = mutableListOf<DatagramLinkListener>()
    val sent = mutableListOf<ByteArray>()
    var isClosed = false

    override fun connect(
        invite: Invite.Hotspot,
        listener: DatagramLinkListener,
    ) {
        listeners += listener
    }

    override fun send(
        bytes: CPointer<ByteVar>,
        count: Int,
    ) {
        sent += bytes.readBytes(count)
    }

    override fun close() {
        isClosed = true
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun DatagramLinkListener.receive(vararg bytes: Byte) {
    bytes.usePinned { onReceived(it.addressOf(0), bytes.size) }
}

@OptIn(ExperimentalCoroutinesApi::class)
class LinkGuestTransportTest {
    private val link = FakeDatagramLink()
    private val transport = LinkGuestTransport(link)

    private fun TestScope.connected(): DatagramLinkListener {
        val result = async { transport.connect(HOTSPOT) }
        runCurrent()
        val listener = link.listeners.last()
        listener.onConnected()
        runCurrent()
        assertEquals(ConnectResult.Connected, result.getCompleted())
        return listener
    }

    @Test
    fun `a link lost before it is up fails the connect with its reason`() =
        runTest {
            val result = async { transport.connect(HOTSPOT) }
            runCurrent()
            link.listeners.last().onLost("No Wi-Fi")

            assertEquals(ConnectResult.Failed("No Wi-Fi"), result.await())
        }

    @Test
    fun `an invite for another transport fails without touching the link`() =
        runTest {
            assertIs<ConnectResult.Failed>(transport.connect(Invite.WifiAware("table-talk")))
            assertEquals(0, link.listeners.size)
        }

    @Test
    fun `datagrams arrive in order and received completes when the link is lost`() =
        runTest {
            val listener = connected()
            listener.receive(1, 2)
            listener.receive(3)
            listener.onLost("Silent")

            val datagrams = transport.received.toList()

            assertEquals(2, datagrams.size)
            assertContentEquals(byteArrayOf(1, 2), datagrams[0])
            assertContentEquals(byteArrayOf(3), datagrams[1])
        }

    @Test
    fun `a reconnect gets a fresh flow that an earlier connection can't reach`() =
        runTest {
            val first = connected()
            first.onLost("Silent")
            val second = connected()

            first.receive(1)
            first.onLost("Silent again")
            second.receive(2)
            val datagrams = async { transport.received.toList() }
            runCurrent()

            assertEquals(false, datagrams.isCompleted)
            transport.close()
            assertContentEquals(byteArrayOf(2), datagrams.await().single())
        }

    @Test
    fun `send reaches the link only while connected`() =
        runTest {
            transport.send(byteArrayOf(1))
            val listener = connected()
            transport.send(byteArrayOf(2))
            listener.onLost("Silent")
            transport.send(byteArrayOf(3))

            assertContentEquals(byteArrayOf(2), link.sent.single())
        }

    @Test
    fun `cancelling a connect closes the link`() =
        runTest {
            val result = async { transport.connect(HOTSPOT) }
            runCurrent()

            result.cancel()
            runCurrent()

            assertEquals(true, link.isClosed)
        }

    @Test
    fun `cancelling a connect that was replaced leaves the new one open`() =
        runTest {
            val replaced = async { transport.connect(HOTSPOT) }
            runCurrent()
            val second = async(start = CoroutineStart.UNDISPATCHED) { transport.connect(HOTSPOT) }

            replaced.cancel()
            runCurrent()

            assertEquals(false, link.isClosed)
            link.listeners.last().onConnected()
            assertEquals(ConnectResult.Connected, second.await())
        }
}
