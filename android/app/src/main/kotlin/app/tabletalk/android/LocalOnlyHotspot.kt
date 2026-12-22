package app.tabletalk.android

import android.content.Context
import android.net.wifi.WifiManager
import android.net.wifi.WifiManager.LocalOnlyHotspotCallback
import android.net.wifi.WifiManager.LocalOnlyHotspotReservation
import android.os.Build

/** Android's [Hotspot]. Callbacks arrive on the main thread. */
internal class LocalOnlyHotspot(
    context: Context,
) : Hotspot {
    private val wifi = context.applicationContext.getSystemService(WifiManager::class.java)

    override fun start(listener: HotspotListener) {
        try {
            wifi.startLocalOnlyHotspot(callback(listener), null)
        } catch (_: SecurityException) {
            listener.onFailed("Allow Table-talk to find nearby devices and turn location on, then try again")
        } catch (_: IllegalStateException) {
            listener.onFailed("A hotspot is already being started; try again in a moment")
        }
    }

    private fun callback(listener: HotspotListener) =
        object : LocalOnlyHotspotCallback() {
            override fun onStarted(reservation: LocalOnlyHotspotReservation) = listener.onStarted(lease(reservation))

            override fun onFailed(reason: Int) = listener.onFailed(failureText(reason))

            override fun onStopped() = listener.onStopped()
        }

    private fun failureText(reason: Int): String =
        when (reason) {
            LocalOnlyHotspotCallback.ERROR_NO_CHANNEL -> {
                "No Wi-Fi channel is free for a hotspot"
            }

            LocalOnlyHotspotCallback.ERROR_INCOMPATIBLE_MODE -> {
                "Turn off your phone's hotspot or tethering, then try again"
            }

            LocalOnlyHotspotCallback.ERROR_TETHERING_DISALLOWED -> {
                "This phone doesn't allow hotspots"
            }

            else -> {
                "The hotspot didn't start"
            }
        }

    private fun lease(reservation: LocalOnlyHotspotReservation): HotspotLease {
        val (name, passphrase) =
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> credentials(reservation)
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> credentialsBeforeAndroid13(reservation)
                else -> credentialsOnAndroid10(reservation)
            }
        return object : HotspotLease {
            override val ssid = name
            override val password = passphrase

            override fun close() = reservation.close()
        }
    }
}
