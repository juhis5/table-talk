package app.tabletalk.android

import android.media.AudioDeviceInfo
import android.os.Build

// Best first: earbuds are what the app is for, and Bluetooth is how most connect. LE headsets
// exist as a device type from API 31.
private val HEADSETS =
    buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(AudioDeviceInfo.TYPE_BLE_HEADSET)
        add(AudioDeviceInfo.TYPE_BLUETOOTH_SCO)
        add(AudioDeviceInfo.TYPE_WIRED_HEADSET)
        add(AudioDeviceInfo.TYPE_USB_HEADSET)
    }

/**
 * The type of headset to talk through, out of the [available] [AudioDeviceInfo] types, or null to
 * leave the choice to the platform's built-in devices.
 */
internal fun chooseHeadsetType(available: List<Int>): Int? = HEADSETS.firstOrNull { it in available }
