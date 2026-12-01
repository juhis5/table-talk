package app.tabletalk.android

import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import app.tabletalk.diagnostics.CrashReportsUiState
import app.tabletalk.table.TableUiState
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.Test

/** Records and verifies the approved screenshots of the first-launch question and the settings screen. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class CrashReportsSnapshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val state =
        CrashReportsUiState(
            showFirstLaunchQuestion = true,
            questionTitle = "Send crash reports?",
            questionBody =
                "Reports never contain audio or personal data, " +
                    "and are sent later when the phone is online.",
            allowLabel = "Allow",
            declineLabel = "Don't allow",
            settingsButtonLabel = "Settings",
            settingsTitle = "Settings",
            switchLabel = "Send crash reports",
            isEnabled = true,
        )

    @Test
    fun firstLaunchQuestionOverTheTable() {
        val table = TableUiState("Table", emptyList(), isJoined = false, actionLabel = "Join")
        compose.setContent {
            TableTalkTheme {
                TableScreen(table, state.settingsButtonLabel, onJoin = {}, onLeave = {}, onOpenSettings = {})
                FirstLaunchQuestion(state, onAllow = {}, onDecline = {})
            }
        }

        compose.onNode(isDialog()).captureRoboImage()
    }

    @Test
    fun settingsWithCrashReportsOn() {
        compose.setContent { TableTalkTheme { SettingsScreen(state, onAllow = {}, onDecline = {}) } }

        compose.onRoot().captureRoboImage()
    }
}
