package app.tabletalk.table

import app.tabletalk.roster.Participant
import app.tabletalk.roster.ParticipantId
import app.tabletalk.roster.Roster
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class TableViewModelTest {
    private class FakeDeviceName(
        var name: String,
    ) : DeviceName {
        override fun current() = name
    }

    private val device = FakeDeviceName("Ana's Pixel")

    @BeforeTest
    fun useTestMainDispatcher() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun restoreMainDispatcher() = Dispatchers.resetMain()

    private fun viewModel(roster: Roster = Roster()) = TableViewModel(device, roster)

    @Test
    fun startsWithAnEmptyTableTheDeviceHasNotJoined() {
        val state = viewModel().uiState.value

        assertEquals(TableUiState("Table", emptyList(), isJoined = false, actionLabel = "Join"), state)
    }

    @Test
    fun seatsTheDeviceUnderItsNameWhenJoining() {
        val viewModel = viewModel()

        viewModel.join()

        assertEquals(listOf("Ana's Pixel"), viewModel.uiState.value.participantNames)
        assertTrue(viewModel.uiState.value.isJoined)
    }

    @Test
    fun readsTheDeviceNameAtTheMomentOfJoining() {
        val viewModel = viewModel()
        device.name = "Renamed phone"

        viewModel.join()

        assertEquals(listOf("Renamed phone"), viewModel.uiState.value.participantNames)
    }

    @Test
    fun keepsOneSeatWhenJoiningTwice() {
        val viewModel = viewModel()

        viewModel.join()
        viewModel.join()

        assertEquals(listOf("Ana's Pixel"), viewModel.uiState.value.participantNames)
    }

    @Test
    fun removesTheDeviceWhenLeaving() {
        val viewModel = viewModel()
        viewModel.join()

        viewModel.leave()

        assertEquals(emptyList(), viewModel.uiState.value.participantNames)
        assertFalse(viewModel.uiState.value.isJoined)
    }

    @Test
    fun emitsOneStateForEachChange() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = viewModel()
            val emitted = mutableListOf<TableUiState>()
            backgroundScope.launch { viewModel.uiState.collect { emitted += it } }

            viewModel.join()
            viewModel.leave()

            assertEquals(listOf(false, true, false), emitted.map { it.isJoined })
        }

    @Test
    fun titlesTheScreenTable() {
        assertEquals("Table", viewModel().uiState.value.title)
    }

    @Test
    fun offersLeaveOnceTheDeviceHasJoined() {
        val viewModel = viewModel()

        viewModel.join()

        assertEquals("Leave", viewModel.uiState.value.actionLabel)
    }

    @Test
    fun offersJoinAgainAfterTheDeviceLeaves() {
        val viewModel = viewModel()
        viewModel.join()

        viewModel.leave()

        assertEquals("Join", viewModel.uiState.value.actionLabel)
    }

    @Test
    fun keepsOtherParticipantsWhenTheDeviceLeaves() {
        val other = Participant(ParticipantId("ben"), "Ben")
        val viewModel = viewModel(Roster(participants = listOf(other)))
        viewModel.join()

        viewModel.leave()

        assertEquals(listOf("Ben"), viewModel.uiState.value.participantNames)
    }

    @Test
    fun showsALocalTableAsConnectedOnlyOnceTheDeviceIsSeated() {
        val viewModel = viewModel()
        assertEquals(LinkStatsUiState("Not connected", emptyList()), viewModel.linkStats.value)

        viewModel.join()

        assertEquals(LinkStatsUiState("Connected", emptyList()), viewModel.linkStats.value)
    }

    @Test
    fun staysOutWhenTheTableIsFull() {
        val other = Participant(ParticipantId("ben"), "Ben")
        val viewModel = viewModel(Roster(participants = listOf(other), limit = 1))

        viewModel.join()

        assertEquals(listOf("Ben"), viewModel.uiState.value.participantNames)
        assertFalse(viewModel.uiState.value.isJoined)
    }
}
