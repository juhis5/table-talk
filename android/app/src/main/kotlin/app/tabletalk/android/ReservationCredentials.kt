package app.tabletalk.android

import android.net.wifi.WifiManager.LocalOnlyHotspotReservation
import android.os.Build
import androidx.annotation.RequiresApi

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun credentials(reservation: LocalOnlyHotspotReservation): HotspotCredentials {
    val config = reservation.softApConfiguration
    // getBytes, because WifiSsid.toString() quotes a UTF-8 name and hex-encodes any other.
    // A name that isn't UTF-8 can't go in the invite, so it counts as missing.
    val ssid = runCatching { config.wifiSsid?.bytes?.decodeToString(throwOnInvalidSequence = true) }.getOrNull()
    return HotspotCredentials(ssid.orEmpty(), config.passphrase.orEmpty())
}

// SoftApConfiguration.ssid is the only way to read the name on Android 11 and 12.
@Suppress("DEPRECATION")
@RequiresApi(Build.VERSION_CODES.R)
internal fun credentialsBeforeAndroid13(reservation: LocalOnlyHotspotReservation): HotspotCredentials {
    val config = reservation.softApConfiguration
    return HotspotCredentials(config.ssid.orEmpty(), config.passphrase.orEmpty())
}

// WifiConfiguration is the only way to read the credentials on Android 10.
@Suppress("DEPRECATION")
internal fun credentialsOnAndroid10(reservation: LocalOnlyHotspotReservation): HotspotCredentials {
    val config = reservation.wifiConfiguration
    return HotspotCredentials(config?.SSID.orEmpty(), config?.preSharedKey.orEmpty())
}
