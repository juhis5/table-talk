package app.tabletalk.android

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.tabletalk.table.TableUiState
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class TableScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private fun show(
        state: TableUiState,
        onJoin: () -> Unit = {},
        onLeave: () -> Unit = {},
    ) = compose.setContent { TableTalkTheme { TableScreen(state, onJoin, onLeave) } }

    private val notJoined = TableUiState(title = "Table", participantNames = listOf("Ben"), isJoined = false)
    private val joined = TableUiState(title = "Table", participantNames = listOf("Ben", "Ana"), isJoined = true)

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
}
