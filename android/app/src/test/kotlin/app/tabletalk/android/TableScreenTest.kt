package app.tabletalk.android

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import app.tabletalk.table.InviteUiState
import app.tabletalk.table.LinkStatsUiState
import app.tabletalk.table.SenderLinkUiState
import app.tabletalk.table.TableUiState
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class TableScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private fun show(
        state: TableUiState,
        linkStats: LinkStatsUiState? = null,
        onJoin: () -> Unit = {},
        onLeave: () -> Unit = {},
        onOpenSettings: () -> Unit = {},
    ) = compose.setContent {
        TableTalkTheme {
            TableScreen(state, "Settings", onJoin, onLeave, onOpenSettings, linkStats = linkStats)
        }
    }

    private val notJoined = TableUiState("Table", listOf("Ben"), isJoined = false, actionLabel = "Join")
    private val joined = TableUiState("Table", listOf("Ben", "Ana"), isJoined = true, actionLabel = "Leave")

    @Test
    fun showsTheTitleAndEveryParticipant() {
        show(joined)

        compose.onNodeWithText("Table").assertExists()
        compose.onNodeWithText("Ben").assertExists()
        compose.onNodeWithText("Ana").assertExists()
    }

    @Test
    fun offersJoinWhenTheDeviceIsNotAtTheTable() {
        show(notJoined)

        compose.onNodeWithText("Join").assertExists()
        compose.onNodeWithText("Leave").assertDoesNotExist()
    }

    @Test
    fun offersLeaveWhenTheDeviceIsAtTheTable() {
        show(joined)

        compose.onNodeWithText("Leave").assertExists()
        compose.onNodeWithText("Join").assertDoesNotExist()
    }

    @Test
    fun reportsAJoinWhenJoinIsPressed() {
        var joins = 0
        show(notJoined, onJoin = { joins++ })

        compose.onNodeWithText("Join").performClick()

        assertEquals(1, joins)
    }

    @Test
    fun reportsALeaveWhenLeaveIsPressed() {
        var leaves = 0
        show(joined, onLeave = { leaves++ })

        compose.onNodeWithText("Leave").performClick()

        assertEquals(1, leaves)
    }

    @Test
    fun saysWhyTheLastTableEnded() {
        show(notJoined.copy(endReason = "The hotspot stopped"))

        compose.onNodeWithText("The hotspot stopped").assertIsDisplayed()
    }

    @Test
    fun showsTheDebugOverlaysConnectionAndSenders() {
        val ben = SenderLinkUiState("Ben", lossPercent = 3, jitterBufferMs = 40, latencyMs = 60)

        show(joined, linkStats = LinkStatsUiState("Connected", listOf(ben)))

        compose.onNodeWithText("Connected").assertExists()
        compose.onNodeWithText("Ben: ${ben.summary}").assertExists()
    }

    @Test
    @Config(qualifiers = "w320dp-h470dp-port")
    fun keepsTheQrWholeAndTheButtonsWithALongRosterOnASmallPhone() = checkHostingWithALongRoster()

    @Test
    @Config(qualifiers = "w640dp-h320dp-land")
    fun keepsTheQrWholeAndTheButtonsWithALongRosterInLandscape() = checkHostingWithALongRoster()

    private fun checkHostingWithALongRoster() {
        val names = List(30) { "Guest $it" }
        show(joined.copy(participantNames = names, invite = InviteUiState("tabletalk:join", "Invite")))

        compose.onNodeWithText("Leave").assertIsDisplayed()
        compose.onNodeWithText("Settings").assertIsDisplayed()
        // Bounds are clipped to what shows, so a QR that is cut off is no longer square.
        val qr = compose.onNodeWithContentDescription("Invite").getBoundsInRoot()
        assertEquals(qr.width.value, qr.height.value, absoluteTolerance = 1f)
        assertTrue(qr.width >= 100.dp, "QR is ${qr.width} wide")
    }

    @Test
    fun reportsAnOpenWhenSettingsIsPressed() {
        var opens = 0
        show(joined, onOpenSettings = { opens++ })

        compose.onNodeWithText("Settings").performClick()

        assertEquals(1, opens)
    }
}
