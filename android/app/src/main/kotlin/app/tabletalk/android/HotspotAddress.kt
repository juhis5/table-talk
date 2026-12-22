package app.tabletalk.android

import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface

/**
 * Android doesn't say which address a LocalOnlyHotspot got, so it is the site-local IPv4 address
 * in [now] that wasn't in [before], or null when there is none yet.
 */
internal fun chooseHotspotAddress(
    before: Set<InetAddress>,
    now: Set<InetAddress>,
): String? =
    (now - before)
        .filterIsInstance<Inet4Address>()
        .filter { it.isSiteLocalAddress }
        .mapNotNull { it.hostAddress }
        // Android numbers hotspots from 192.168/16, so prefer it if mobile data comes up meanwhile.
        .minByOrNull { if (it.startsWith("192.168.")) 0 else 1 }

/** The addresses of every network interface that is up, loopback excluded. */
internal fun localAddresses(): Set<InetAddress> =
    NetworkInterface
        .getNetworkInterfaces()
        ?.toList()
        .orEmpty()
        .filter { it.isUp && !it.isLoopback }
        .flatMap { it.inetAddresses.toList() }
        .toSet()
