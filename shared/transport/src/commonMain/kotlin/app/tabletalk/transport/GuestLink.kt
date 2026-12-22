package app.tabletalk.transport

import kotlin.jvm.JvmInline

/** One connected guest as the host's transport sees it. The adapter assigns [id]; it is not the protocol sender id. */
@JvmInline
value class GuestLink(
    val id: Int,
)

/** Opaque [bytes] received from the guest at [from]. */
class Datagram(
    val from: GuestLink,
    val bytes: ByteArray,
)
