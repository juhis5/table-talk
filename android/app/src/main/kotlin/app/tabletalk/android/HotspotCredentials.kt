package app.tabletalk.android

import android.net.wifi.WifiManager.LocalOnlyHotspotReservation
import android.os.Build
import androidx.annotation.RequiresApi

// Name then password; an open network has an empty password.

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun credentials(reservation: LocalOnlyHotspotReservation): Pair<String, String> {
    val config = reservation.softApConfiguration
    // getBytes, because WifiSsid.toString() quotes a UTF-8 name and hex-encodes any other.
    return config.wifiSsid
        ?.bytes
        ?.decodeToString()
        .orEmpty() to config.passphrase.orEmpty()
}

// SoftApConfiguration.ssid is the only way to read the name on Android 11 and 12.
@Suppress("DEPRECATION")
@RequiresApi(Build.VERSION_CODES.R)
internal fun credentialsBeforeAndroid13(reservation: LocalOnlyHotspotReservation): Pair<String, String> {
    val config = reservation.softApConfiguration
    return config.ssid.orEmpty() to config.passphrase.orEmpty()
}

// WifiConfiguration is the only way to read the credentials on Android 10.
@Suppress("DEPRECATION")
internal fun credentialsOnAndroid10(reservation: LocalOnlyHotspotReservation): Pair<String, String> {
    val config = reservation.wifiConfiguration
    return config?.SSID.orEmpty() to config?.preSharedKey.orEmpty()
}
