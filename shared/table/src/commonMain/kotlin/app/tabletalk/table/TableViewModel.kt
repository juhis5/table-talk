package app.tabletalk.table

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tabletalk.roster.JoinResult
import app.tabletalk.roster.Participant
import app.tabletalk.roster.ParticipantId
import app.tabletalk.roster.Roster
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

// Until peers arrive over the network, this device is the only participant.
private val LOCAL_ID = ParticipantId("local")

/** Joins and leaves the table as this device and exposes the result as [uiState]. */
class TableViewModel(
    private val deviceName: DeviceName,
    initialRoster: Roster,
) : ViewModel() {
    /** Starts at an empty table: a constructor of its own, because Swift doesn't see default arguments. */
    constructor(deviceName: DeviceName) : this(deviceName, Roster())

    private val roster = MutableStateFlow(initialRoster)

    val uiState: StateFlow<TableUiState> =
        roster
            .map { it.toUiState() }
            .stateIn(viewModelScope, SharingStarted.Eagerly, initialRoster.toUiState())

    /** Seats this device under its current name; does nothing if it is seated or the table is full. */
    fun join() {
        roster.update { current ->
            when (val result = current.join(Participant(LOCAL_ID, deviceName.current()))) {
                is JoinResult.Joined -> result.roster
                JoinResult.AlreadyJoined, JoinResult.TableFull -> current
            }
        }
    }

    /** Removes this device from the table. */
    fun leave() {
        roster.update { it.leave(LOCAL_ID) }
    }

    private fun Roster.toUiState(): TableUiState {
        val isJoined = LOCAL_ID in this
        return TableUiState(
            title = "Table",
            participantNames = participants.map { it.name },
            isJoined = isJoined,
            actionLabel = if (isJoined) "Leave" else "Join",
        )
    }
}
