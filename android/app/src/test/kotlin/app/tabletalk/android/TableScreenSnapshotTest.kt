package app.tabletalk.android

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import app.tabletalk.table.TableUiState
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.Test

/**
 * Records and verifies the approved screenshot of the table screen.
 *
 * Record on Linux (a cloud session or CI), never on macOS: verification compares with a threshold of 0, and
 * font rendering differs between the two.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class TableScreenSnapshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun tableWithTwoParticipantsAndTheDeviceJoined() {
        val state = TableUiState("Table", listOf("Ben's iPhone", "Ana's Pixel"), isJoined = true, actionLabel = "Leave")
        compose.setContent {
            TableTalkTheme { TableScreen(state, "Settings", onJoin = {}, onLeave = {}, onOpenSettings = {}) }
        }

        compose.onRoot().captureRoboImage()
    }
}
