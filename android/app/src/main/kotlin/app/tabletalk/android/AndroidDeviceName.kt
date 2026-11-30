package app.tabletalk.android

import android.content.ContentResolver
import android.os.Build
import android.provider.Settings
import app.tabletalk.table.DeviceName

/** The name the user gave the phone in Settings, or its model when it has none. */
class AndroidDeviceName(
    private val resolver: ContentResolver,
) : DeviceName {
    override fun current(): String =
        Settings.Global
            .getString(resolver, Settings.Global.DEVICE_NAME)
            ?.takeIf { it.isNotBlank() }
            ?: Build.MODEL
}
