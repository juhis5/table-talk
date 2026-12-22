package app.tabletalk.android

/** The system's LocalOnlyHotspot, behind a seam so [HotspotTransport] can be tested without one. */
internal interface Hotspot {
    /** Asks for a hotspot. [listener] hears the outcome, on any thread and possibly before this returns. */
    fun start(listener: HotspotListener)
}

internal interface HotspotListener {
    /** The hotspot is up and held by [lease] until it is closed. */
    fun onStarted(lease: HotspotLease)

    /** The hotspot didn't start, or tethering took a running one over; [reason] is text to show. */
    fun onFailed(reason: String)

    /** The system took the hotspot down. */
    fun onStopped()
}

/** A running hotspot and the credentials to join it. Closing gives it up. */
internal interface HotspotLease : AutoCloseable {
    val credentials: HotspotCredentials

    override fun close()
}

/** What a guest needs to join the hotspot. [password] is empty for an open network. */
internal data class HotspotCredentials(
    val ssid: String,
    val password: String,
) {
    /** Keeps the password out of logs. */
    override fun toString(): String = "HotspotCredentials(ssid=$ssid, password=***)"
}
