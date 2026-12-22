package app.tabletalk.android

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/**
 * The runtime permissions hosting a table still needs to ask for on this Android version, given
 * what [isGranted] already. Only the notification one can be refused without stopping the table.
 */
internal fun missingHostPermissions(isGranted: (String) -> Boolean): List<String> {
    val needed =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            listOf(
                Manifest.permission.RECORD_AUDIO,
                Manifest.permission.NEARBY_WIFI_DEVICES,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        } else {
            listOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.ACCESS_FINE_LOCATION)
        }
    val missing = needed.filterNot(isGranted)
    // Android 12 ignores a request for fine location that doesn't ask for coarse with it, even
    // when coarse is already granted.
    val asksForLocation = Manifest.permission.ACCESS_FINE_LOCATION in missing
    return if (asksForLocation) missing + Manifest.permission.ACCESS_COARSE_LOCATION else missing
}

/**
 * What the host button does: asks for the missing permissions, then calls [onHost] whatever the
 * answers, because a refusal that matters ends the table with a reason on screen.
 */
@Composable
internal fun hostAction(onHost: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val request =
        rememberLauncherForActivityResult(RequestMultiplePermissions()) { answers ->
            // Empty means nobody answered, as after a second tap while the dialog is still opening.
            if (answers.isNotEmpty()) onHost()
        }
    return {
        val missing =
            missingHostPermissions { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) onHost() else request.launch(missing.toTypedArray())
    }
}
