package app.tabletalk.android

import android.os.Build
import android.provider.Settings
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class AndroidDeviceNameTest {
    private val resolver = RuntimeEnvironment.getApplication().contentResolver
    private val deviceName = AndroidDeviceName(resolver)

    @Test
    fun usesTheNameTheUserGaveTheDevice() {
        Settings.Global.putString(resolver, Settings.Global.DEVICE_NAME, "Ana's Pixel")

        assertEquals("Ana's Pixel", deviceName.current())
    }

    @Test
    fun fallsBackToTheModelWhenTheDeviceHasNoName() {
        assertEquals(Build.MODEL, deviceName.current())
    }

    @Test
    fun fallsBackToTheModelWhenTheNameIsBlank() {
        Settings.Global.putString(resolver, Settings.Global.DEVICE_NAME, " ")

        assertEquals(Build.MODEL, deviceName.current())
    }
}
