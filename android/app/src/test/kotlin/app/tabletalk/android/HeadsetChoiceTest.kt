package app.tabletalk.android

import android.media.AudioDeviceInfo.TYPE_BLE_HEADSET
import android.media.AudioDeviceInfo.TYPE_BLUETOOTH_SCO
import android.media.AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
import android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
import android.media.AudioDeviceInfo.TYPE_USB_HEADSET
import android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals

// Robolectric supplies the SDK level, which decides whether LE headsets exist.
@RunWith(RobolectricTestRunner::class)
class HeadsetChoiceTest {
    @Test
    fun bluetoothComesBeforeWiredAndTheBuiltInDevicesAreLeftToThePlatform() {
        val builtIn = listOf(TYPE_BUILTIN_EARPIECE, TYPE_BUILTIN_SPEAKER)
        val cases =
            listOf(
                builtIn to null,
                builtIn + TYPE_USB_HEADSET to TYPE_USB_HEADSET,
                builtIn + TYPE_USB_HEADSET + TYPE_WIRED_HEADSET to TYPE_WIRED_HEADSET,
                builtIn + TYPE_WIRED_HEADSET + TYPE_BLUETOOTH_SCO to TYPE_BLUETOOTH_SCO,
                builtIn + TYPE_BLUETOOTH_SCO + TYPE_BLE_HEADSET to TYPE_BLE_HEADSET,
            )
        for ((available, expected) in cases) {
            assertEquals(expected, chooseHeadsetType(available), "Available: $available")
        }
    }
}
