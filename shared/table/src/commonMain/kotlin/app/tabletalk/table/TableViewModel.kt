package app.tabletalk.table

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tabletalk.roster.Roster
import app.tabletalk.session.LinkStats
import app.tabletalk.session.Session
import app.tabletalk.session.SessionState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Joins and leaves the table through a [Session] and exposes it as [uiState]. */
class TableViewModel private constructor(
    private val newSession: () -> Session,
    firstSession: Session?,
) : ViewModel() {
    /** [newSession] makes the session for each visit to a table, when [join] is called. */
    constructor(newSession: () -> Session) : this(newSession, null)

    /** A table on this phone only. A constructor of its own: Swift doesn't see default arguments. */
    constructor(deviceName: DeviceName) : this(deviceName, Roster())

    constructor(deviceName: DeviceName, initialRoster: Roster) : this(LocalSession(deviceName, initialRoster))

    private constructor(local: LocalSession) : this({ local }, local)

    private val session = MutableStateFlow(firstSession)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<TableUiState> =
        session
            .flatMapLatest { it?.state ?: flowOf(SessionState.Idle) }
            .map { it.toUiState() }
            .stateIn(viewModelScope, SharingStarted.Eagerly, currentState().toUiState())

    /** The connection and how each voice is arriving, for the debug overlay. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val linkStats: StateFlow<LinkStatsUiState> =
        session
            .flatMapLatest { current ->
                val state = current?.state ?: flowOf(SessionState.Idle)
                combine(state, current?.stats ?: flowOf(LinkStats()), ::linkStatsUiState)
            }.stateIn(viewModelScope, SharingStarted.Eagerly, linkStatsUiState(currentState(), LinkStats()))

    /** Starts or joins a table; does nothing while already at one. */
    fun join() {
        val current = session.value?.takeUnless { it.state.value is SessionState.Ended }
        (current ?: newSession().also { session.value = it }).start()
    }

    /** Leaves the table. */
    fun leave() {
        session.value?.leave()
    }

    override fun onCleared() = leave()

    private fun currentState() = session.value?.state?.value ?: SessionState.Idle

    private fun SessionState.toUiState(): TableUiState {
        val active = this as? SessionState.Active
        // While connecting the button already offers leave, the only way out of a join that hangs.
        val isJoined = this == SessionState.Connecting || (active != null && active.ownId in active.roster)
        return TableUiState(
            title = "Table",
            participantNames =
                active
                    ?.roster
                    ?.participants
                    ?.map { it.name }
                    .orEmpty(),
            isJoined = isJoined,
            actionLabel = if (isJoined) "Leave" else "Join",
            endReason = (this as? SessionState.Ended)?.reason,
        )
    }
}
