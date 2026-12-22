package app.tabletalk.transport

import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi

/**
 * The datagram socket to a hotspot host, implemented in Swift and driven by [LinkGuestTransport].
 *
 * Bytes cross as pointers because Swift can read a KotlinByteArray only one element per call.
 */
@OptIn(ExperimentalForeignApi::class)
interface DatagramLink {
    /** Drops any earlier connection, then connects to [invite]'s host and reports to [listener]. */
    fun connect(
        invite: Invite.Hotspot,
        listener: DatagramLinkListener,
    )

    /**
     * Sends one datagram of [count] bytes, or nothing when not connected.
     *
     * Runs on the audio-processing thread: it must copy [bytes] before returning and never block.
     */
    fun send(
        bytes: CPointer<ByteVar>,
        count: Int,
    )

    /** Disconnects. No listener is called after this returns. */
    fun close()
}

/**
 * What a [DatagramLink] reports about one connection. Call it from any thread, one call at a time,
 * and don't call back into the link from inside a call.
 */
@OptIn(ExperimentalForeignApi::class)
interface DatagramLinkListener {
    /** Datagrams can be sent and received. */
    fun onConnected()

    /** One datagram of [count] bytes. [bytes] is only valid during the call. */
    fun onReceived(
        bytes: CPointer<ByteVar>,
        count: Int,
    )

    /** The connection failed or ended. [reason] is shown to the user if [onConnected] never came. */
    fun onLost(reason: String)
}
