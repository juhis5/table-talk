package app.tabletalk.android

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import app.tabletalk.table.InviteUiState
import app.tabletalk.table.LinkStatsUiState
import app.tabletalk.table.SenderLinkUiState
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

    @Test
    fun startScreenOfAHost() = snapshot(TableUiState("Table", emptyList(), isJoined = false, "Host a table"))

    @Test
    fun startScreenAfterATableWasRefused() =
        snapshot(TableUiState("Table", emptyList(), isJoined = false, "Host a table", endReason = NOT_ALLOWED))

    @Test
    fun openingATable() = snapshot(TableUiState("Table", emptyList(), isJoined = true, "Leave"))

    @Test
    fun hostingWithTheQrAndTheRoster() = snapshot(hosting)

    @Test
    fun hostingWithTheDebugOverlay() {
        val senders = listOf(SenderLinkUiState("Ben's iPhone", lossPercent = 3, jitterBufferMs = 40, latencyMs = 60))

        snapshot(hosting, LinkStatsUiState("Connected", senders))
    }

    private val hosting =
        TableUiState(
            "Table",
            listOf("Ana's Pixel", "Ben's iPhone"),
            isJoined = true,
            actionLabel = "Leave",
            invite =
                InviteUiState(
                    "tabletalk:join?v=1&t=hotspot&ssid=AndroidShare_1234&pw=secret&ip=192.168.49.1&port=50000&end=1",
                    "QR code to join this table",
                ),
        )

    private fun snapshot(
        state: TableUiState,
        linkStats: LinkStatsUiState? = null,
    ) {
        compose.setContent {
            TableTalkTheme { TableScreen(state, "Settings", {}, {}, {}, linkStats = linkStats) }
        }

        compose.onRoot().captureRoboImage()
    }
}
