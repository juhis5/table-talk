package app.tabletalk.android

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.Manifest.permission.NEARBY_WIFI_DEVICES
import android.Manifest.permission.POST_NOTIFICATIONS
import android.Manifest.permission.RECORD_AUDIO
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.core.app.ActivityOptionsCompat
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals

/** Takes permission requests instead of showing a dialog, and answers the latest with [answer]. */
private class RecordingRegistry :
    ActivityResultRegistry(),
    ActivityResultRegistryOwner {
    override val activityResultRegistry = this
    private var latestRequest = 0

    override fun <I, O> onLaunch(
        requestCode: Int,
        contract: ActivityResultContract<I, O>,
        input: I,
        options: ActivityOptionsCompat?,
    ) {
        latestRequest = requestCode
    }

    fun answer(answers: Map<String, Boolean>) {
        dispatchResult(latestRequest, answers)
    }
}

@RunWith(RobolectricTestRunner::class)
class HostPermissionsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun hostingWaitsForAnAnswerToThePermissionRequest() {
        val registry = RecordingRegistry()
        var hosted = 0
        lateinit var host: () -> Unit
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registry) {
                host = hostAction { hosted++ }
            }
        }

        compose.runOnIdle { host() }
        registry.answer(emptyMap())
        assertEquals(0, hosted)

        compose.runOnIdle { host() }
        registry.answer(mapOf(RECORD_AUDIO to false))
        assertEquals(1, hosted)
    }

    @Test
    @Config(sdk = [32])
    fun beforeAndroid13HostingAsksForTheMicrophoneAndLocation() {
        assertEquals(
            listOf(RECORD_AUDIO, ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION),
            missingHostPermissions { false },
        )
        assertEquals(
            listOf(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION),
            missingHostPermissions { it == RECORD_AUDIO || it == ACCESS_COARSE_LOCATION },
        )
    }

    @Test
    @Config(sdk = [33])
    fun fromAndroid13HostingAsksOnlyForWhatIsNotGrantedYet() {
        assertEquals(
            listOf(RECORD_AUDIO, NEARBY_WIFI_DEVICES, POST_NOTIFICATIONS),
            missingHostPermissions { false },
        )
        assertEquals(
            listOf(POST_NOTIFICATIONS),
            missingHostPermissions { it == RECORD_AUDIO || it == NEARBY_WIFI_DEVICES },
        )
    }
}
