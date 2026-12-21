package app.tabletalk.transport

/**
 * What a guest needs to reach the host's link: which transport, and where (ADR 0018). Wi-Fi Aware
 * and Apple peer-to-peer Wi-Fi share the [WifiAware] case.
 */
sealed interface Invite {
    /** The host's hotspot, for guests on a phone that can't use [WifiAware]. */
    data class Hotspot(
        val ssid: String,
        val password: String,
        val hostAddress: String,
        val port: Int,
    ) : Invite

    data class WifiAware(
        val serviceName: String,
    ) : Invite
}
