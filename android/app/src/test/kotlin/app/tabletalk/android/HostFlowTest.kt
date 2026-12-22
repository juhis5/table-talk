package app.tabletalk.android

import androidx.compose.runtime.getValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tabletalk.roster.Participant
import app.tabletalk.roster.ParticipantId
import app.tabletalk.roster.Roster
import app.tabletalk.session.SessionState
import app.tabletalk.table.TableRole
import app.tabletalk.table.TableViewModel
import app.tabletalk.transport.Invite
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test

private const val QR = "QR code to join this table"

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class HostFlowTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun hostingShowsTheQrAndEndingTheTableReturnsToTheStartScreen() {
        val session = FakeSession()
        val viewModel = TableViewModel(TableRole.HOST) { session }
        compose.setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            TableTalkTheme { TableScreen(state, "Settings", viewModel::join, viewModel::leave, onOpenSettings = {}) }
        }

        compose.onNodeWithText("Host a table").performClick()
        compose.runOnIdle {
            val ana = Participant(ParticipantId("0"), "Ana's Pixel")
            session.invite.value = Invite.Hotspot("AndroidShare_1234", "secret", "192.168.49.1", 50000)
            session.state.value = SessionState.Active(Roster(listOf(ana)), ownId = ana.id)
        }

        compose.onNodeWithContentDescription(QR).assertExists()
        compose.onNodeWithText("Ana's Pixel").assertExists()

        compose.onNodeWithText("Leave").performClick()

        compose.onNodeWithText("Host a table").assertExists()
        compose.onNodeWithContentDescription(QR).assertDoesNotExist()
    }
}
