package app.tabletalk.transport

/** What a guest needs to reach the host: which **Transport** the table runs over, and where (ADR 0018). */
sealed interface Invite {
    /** An Android host's LocalOnlyHotspot: join its Wi-Fi, then send UDP to [hostAddress] on [port]. */
    data class Hotspot(
        val ssid: String,
        val password: String,
        val hostAddress: String,
        val port: Int,
    ) : Invite {
        /** Keeps the Wi-Fi password out of logs. */
        override fun toString(): String = "Hotspot(ssid=$ssid, password=***, hostAddress=$hostAddress, port=$port)"
    }

    /** An iPhone host on Wi-Fi Aware: pair with the service named [serviceName]. */
    data class WifiAware(
        val serviceName: String,
    ) : Invite

    /**
     * An iPhone host on Apple peer-to-peer Wi-Fi, its fallback when Wi-Fi Aware fails: browse for
     * the service named [serviceName], no pairing needed.
     */
    data class PeerToPeer(
        val serviceName: String,
    ) : Invite
}
