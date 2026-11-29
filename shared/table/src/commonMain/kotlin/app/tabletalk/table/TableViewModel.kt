package app.tabletalk.table

import androidx.lifecycle.ViewModel
import app.tabletalk.roster.JoinResult
import app.tabletalk.roster.Participant
import app.tabletalk.roster.ParticipantId
import app.tabletalk.roster.Roster
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Joins and leaves the table as this device and exposes the result as [uiState].
 *
 * Actions are called from the UI thread, one at a time.
 */
class TableViewModel(
    private val deviceName: DeviceName,
    initialRoster: Roster = Roster(),
) : ViewModel() {
    private var roster = initialRoster
    private val state = MutableStateFlow(initialRoster.toUiState())

    val uiState: StateFlow<TableUiState> = state.asStateFlow()

    /** Seats this device under its current name; does nothing if it is seated or the table is full. */
    fun join() {
        val result = roster.join(Participant(LOCAL_ID, deviceName.current()))
        if (result is JoinResult.Joined) show(result.roster)
    }

    /** Removes this device from the table. */
    fun leave() {
        show(roster.leave(LOCAL_ID))
    }

    private fun show(newRoster: Roster) {
        roster = newRoster
        state.value = newRoster.toUiState()
    }

    private fun Roster.toUiState() =
        TableUiState(
            title = TITLE,
            participantNames = participants.map { it.name },
            isJoined = LOCAL_ID in this,
        )

    private companion object {
        // Until peers arrive over the network, this device is the only participant.
        val LOCAL_ID = ParticipantId("local")
        const val TITLE = "Table"
    }
}
