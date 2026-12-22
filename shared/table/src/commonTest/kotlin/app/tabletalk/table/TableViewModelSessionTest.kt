package app.tabletalk.table

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.tabletalk.roster.Participant
import app.tabletalk.roster.ParticipantId
import app.tabletalk.roster.Roster
import app.tabletalk.session.LinkStats
import app.tabletalk.session.SenderStats
import app.tabletalk.session.Session
import app.tabletalk.session.SessionState
import app.tabletalk.transport.Invite
import app.tabletalk.transport.InviteDecoding
import app.tabletalk.transport.InvitePayload
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class TableViewModelSessionTest {
    private class FakeSession : Session {
        override val state = MutableStateFlow<SessionState>(SessionState.Idle)
        override val stats = MutableStateFlow(LinkStats())
        override val invite = MutableStateFlow<Invite?>(null)
        var starts = 0
        var leaves = 0

        override fun start() {
            starts++
        }

        override fun leave() {
            leaves++
        }
    }

    private val made = mutableListOf<FakeSession>()

    @BeforeTest
    fun useTestMainDispatcher() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun restoreMainDispatcher() = Dispatchers.resetMain()

    private fun viewModel() = TableViewModel { FakeSession().also { made += it } }

    private fun atTable(vararg names: String): SessionState.Active {
        val people = names.mapIndexed { id, name -> Participant(ParticipantId("$id"), name) }
        return SessionState.Active(Roster(people), ownId = ParticipantId("1"))
    }

    @Test
    fun startsNotJoinedWithoutMakingASession() {
        val viewModel = viewModel()

        val notJoined = TableUiState("Table", emptyList(), isJoined = false, actionLabel = "Join")
        assertEquals(notJoined, viewModel.uiState.value)
        assertEquals(0, made.size)
    }

    @Test
    fun showsAnInitialRosterBeforeTheMainDispatcherRuns() {
        Dispatchers.setMain(StandardTestDispatcher())
        val roster = Roster(listOf(Participant(ParticipantId("ben"), "Ben")))
        val device =
            object : DeviceName {
                override fun current() = "Ana's Pixel"
            }

        val state = TableViewModel(device, roster).uiState.value

        assertEquals(listOf("Ben"), state.participantNames)
        assertNull(state.endReason)
    }

    @Test
    fun showsTheSessionsRoster() {
        val viewModel = viewModel()
        viewModel.join()

        made.single().state.value = atTable("Ana", "Ben")

        assertEquals(
            TableUiState("Table", listOf("Ana", "Ben"), isJoined = true, actionLabel = "Leave"),
            viewModel.uiState.value,
        )
        assertEquals(1, made.single().starts)
    }

    @Test
    fun offersLeaveWhileConnecting() {
        val viewModel = viewModel()
        viewModel.join()

        made.single().state.value = SessionState.Connecting

        val connecting = TableUiState("Table", emptyList(), isJoined = true, actionLabel = "Leave")
        assertEquals(connecting, viewModel.uiState.value)
    }

    @Test
    fun showsWhyTheSessionEnded() {
        val viewModel = viewModel()
        viewModel.join()

        made.single().state.value = SessionState.Ended("Lost the connection to the host")

        assertEquals(
            TableUiState("Table", emptyList(), false, "Join", endReason = "Lost the connection to the host"),
            viewModel.uiState.value,
        )
    }

    @Test
    fun aHostIsOfferedToHostAndThenToLeave() {
        val viewModel = TableViewModel(TableRole.HOST) { FakeSession().also { made += it } }
        assertEquals("Host a table", viewModel.uiState.value.actionLabel)
        viewModel.join()

        made.single().state.value = atTable("Ana", "Ben")
        assertEquals("Leave", viewModel.uiState.value.actionLabel)
        made.single().state.value = SessionState.Ended(null)

        assertEquals("Host a table", viewModel.uiState.value.actionLabel)
    }

    @Test
    fun showsTheInviteAsQrTextWhileTheSessionHasOne() {
        val viewModel = viewModel()
        viewModel.join()
        made.single().state.value = atTable("Ana", "Ben")
        val invite = Invite.Hotspot("AndroidShare_1234", "secret", "192.168.49.1", 50000)

        made.single().invite.value = invite

        val shown = viewModel.uiState.value
        assertEquals(InviteDecoding.Decoded(invite), InvitePayload.decode(shown.invite?.text.orEmpty()))
        assertEquals("QR code to join this table", shown.invite?.description)

        made.single().invite.value = null

        assertNull(viewModel.uiState.value.invite)
    }

    @Test
    fun labelsTheConnectionAsTheSessionMoves() {
        val viewModel = viewModel()
        assertEquals(LinkStatsUiState("Not connected", emptyList()), viewModel.linkStats.value)
        viewModel.join()
        val labels =
            listOf(SessionState.Connecting, atTable("Ana", "Ben"), SessionState.Ended(null)).map {
                made.single().state.value = it
                viewModel.linkStats.value.connectionLabel
            }

        assertEquals(listOf("Connecting", "Connected", "Ended"), labels)
    }

    @Test
    fun showsEachSendersStatsUnderItsNameOrElseItsId() {
        val viewModel = viewModel()
        viewModel.join()
        made.single().state.value = atTable("Ana", "Ben")

        made.single().stats.value =
            LinkStats(
                listOf(
                    SenderStats(ParticipantId("0"), lossPercent = 3, jitterBufferMs = 40, latencyMs = 60),
                    SenderStats(ParticipantId("7"), lossPercent = 0, jitterBufferMs = 50, latencyMs = 70),
                ),
            )

        val shown = viewModel.linkStats.value
        assertEquals("Connected", shown.connectionLabel)
        assertEquals(
            listOf(listOf("Ana", 3, 40, 60), listOf("7", 0, 50, 70)),
            shown.senders.map { listOf(it.name, it.lossPercent, it.jitterBufferMs, it.latencyMs) },
        )
        assertEquals("Loss 3% · Buffer 40 ms · Latency about 60 ms", shown.senders.first().summary)
    }

    @Test
    fun writesEachSendersNumbersAsOneLine() {
        val sender = SenderLinkUiState("Ana", lossPercent = 2, jitterBufferMs = 40, latencyMs = 85)

        assertEquals("Loss 2% · Buffer 40 ms · Latency about 85 ms", sender.summary)
    }

    @Test
    fun leavesTheSession() {
        val viewModel = viewModel()
        viewModel.join()

        viewModel.leave()

        assertEquals(1, made.single().leaves)
    }

    @Test
    fun makesANewSessionOnlyOnceTheLastOneHasEnded() {
        val viewModel = viewModel()
        viewModel.join()
        viewModel.join()
        assertEquals(1, made.size)

        made.single().state.value = SessionState.Ended(null)
        viewModel.join()

        assertEquals(2, made.size)
        assertEquals(1, made.last().starts)
        made.last().state.value = atTable("Ana", "Ben")
        assertEquals(listOf("Ana", "Ben"), viewModel.uiState.value.participantNames)
    }

    @Test
    fun leavesTheSessionWhenCleared() {
        val store = ViewModelStore()
        val owner =
            object : ViewModelStoreOwner {
                override val viewModelStore = store
            }
        val factory = viewModelFactory { initializer { viewModel() } }
        ViewModelProvider.create(owner, factory)[TableViewModel::class].join()

        store.clear()

        assertEquals(1, made.single().leaves)
    }
}
