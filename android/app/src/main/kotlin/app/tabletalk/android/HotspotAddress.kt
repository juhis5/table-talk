package app.tabletalk.android

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.util.concurrent.ConcurrentHashMap

/**
 * Android doesn't say which address a LocalOnlyHotspot got, so it is the site-local IPv4 address in
 * [now] that wasn't in [before]. With [allowExisting] an address from before will do: Android gives
 * a hotspot its last address back, and apps share one hotspot. Null when there is none yet.
 */
internal fun chooseHotspotAddress(
    before: Set<InetAddress>,
    now: Set<InetAddress>,
    allowExisting: Boolean,
): Inet4Address? {
    val candidates = now.filterIsInstance<Inet4Address>().filter { it.isSiteLocalAddress }
    return likeliest(candidates.filter { it !in before })
        ?: likeliest(candidates).takeIf { allowExisting }
}

// Android numbers hotspots from 192.168/16, so prefer it if mobile data comes up meanwhile.
private fun likeliest(addresses: List<Inet4Address>): Inet4Address? =
    addresses.minByOrNull { if (it.hostAddress.orEmpty().startsWith("192.168.")) 0 else 1 }

/** The addresses this phone has that could be its hotspot's. Closing stops watching for changes. */
internal interface HostAddresses : AutoCloseable {
    fun current(): Set<InetAddress>

    override fun close()
}

/**
 * [HostAddresses] that leaves out every network the phone is a client of, such as the venue's
 * Wi-Fi. Android reports those, but not its own hotspot.
 */
internal class NonClientAddresses(
    context: Context,
) : ConnectivityManager.NetworkCallback(),
    HostAddresses {
    private val connectivity = context.applicationContext.getSystemService(ConnectivityManager::class.java)
    private val clientAddresses = ConcurrentHashMap<Network, Set<InetAddress>>()

    init {
        // A request leaves VPNs out unless told otherwise.
        val everyNetwork = NetworkRequest.Builder().removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build()
        connectivity.registerNetworkCallback(everyNetwork, this)
    }

    override fun onLinkPropertiesChanged(
        network: Network,
        linkProperties: LinkProperties,
    ) {
        clientAddresses[network] = linkProperties.linkAddresses.map { it.address }.toSet()
    }

    override fun onLost(network: Network) {
        clientAddresses.remove(network)
    }

    override fun current(): Set<InetAddress> {
        // Before the networks, so that an address from a network joined meanwhile isn't missed.
        val local = localAddresses()
        // The callbacks lag behind, so ask for the network in use, usually the venue's Wi-Fi.
        connectivity.activeNetwork?.let { active ->
            connectivity.getLinkProperties(active)?.let { onLinkPropertiesChanged(active, it) }
        }
        return local - clientAddresses.values.flatten().toSet()
    }

    override fun close() = connectivity.unregisterNetworkCallback(this)
}

private fun localAddresses(): Set<InetAddress> =
    NetworkInterface
        .getNetworkInterfaces()
        ?.toList()
        .orEmpty()
        .filter { it.isUp && !it.isLoopback }
        .flatMap { it.inetAddresses.toList() }
        .toSet()
