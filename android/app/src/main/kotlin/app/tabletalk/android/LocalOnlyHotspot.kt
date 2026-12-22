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
            listener.onFailed(permissionText())
        } catch (_: IllegalStateException) {
            listener.onFailed("A hotspot is already being started; try again in a moment")
        }
    }

    private fun callback(listener: HotspotListener) =
        object : LocalOnlyHotspotCallback() {
            override fun onStarted(reservation: LocalOnlyHotspotReservation) {
                val credentials = credentialsOf(reservation)
                if (credentials.ssid.isEmpty()) {
                    reservation.close()
                    listener.onFailed("The phone didn't say what its hotspot is called")
                } else {
                    listener.onStarted(lease(reservation, credentials))
                }
            }

            override fun onFailed(reason: Int) = listener.onFailed(failureText(reason))

            override fun onStopped() = listener.onStopped()
        }

    private fun failureText(reason: Int): String =
        when (reason) {
            LocalOnlyHotspotCallback.ERROR_NO_CHANNEL -> {
                "No Wi-Fi channel is free for a hotspot"
            }

            LocalOnlyHotspotCallback.ERROR_INCOMPATIBLE_MODE -> {
                "Turn off tethering, keep Table-talk open and try again"
            }

            LocalOnlyHotspotCallback.ERROR_TETHERING_DISALLOWED -> {
                "This phone doesn't allow hotspots"
            }

            else -> {
                "The hotspot didn't start"
            }
        }

    private fun permissionText(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            "Allow Table-talk to find nearby devices, then try again"
        } else {
            "Allow Table-talk to use location, turn location on, then try again"
        }

    private fun credentialsOf(reservation: LocalOnlyHotspotReservation): HotspotCredentials =
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> credentials(reservation)
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> credentialsBeforeAndroid13(reservation)
            else -> credentialsOnAndroid10(reservation)
        }

    private fun lease(
        reservation: LocalOnlyHotspotReservation,
        joinWith: HotspotCredentials,
    ) = object : HotspotLease {
        override val credentials = joinWith

        override fun close() = reservation.close()
    }
}
