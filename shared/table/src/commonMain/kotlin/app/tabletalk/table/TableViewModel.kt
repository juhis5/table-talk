package app.tabletalk.table

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tabletalk.roster.Roster
import app.tabletalk.session.LinkStats
import app.tabletalk.session.Session
import app.tabletalk.session.SessionState
import app.tabletalk.transport.Invite
import app.tabletalk.transport.InvitePayload
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

/** How this phone gets to a table, which decides how the screen words it. */
enum class TableRole {
    HOST,
    GUEST,
}

/** Joins and leaves the table through a [Session] and exposes it as [uiState]. */
class TableViewModel private constructor(
    private val role: TableRole,
    private val newSession: () -> Session,
    firstSession: Session?,
) : ViewModel() {
    /** A guest's table. [newSession] makes the session for each visit, when [join] is called. */
    constructor(newSession: () -> Session) : this(TableRole.GUEST, newSession)

    /** Like the constructor above, for the given [role]. */
    constructor(role: TableRole, newSession: () -> Session) : this(role, newSession, null)

    /** A table on this phone only. A constructor of its own: Swift doesn't see default arguments. */
    constructor(deviceName: DeviceName) : this(deviceName, Roster())

    constructor(deviceName: DeviceName, initialRoster: Roster) : this(LocalSession(deviceName, initialRoster))

    private constructor(local: LocalSession) : this(TableRole.GUEST, { local }, local)

    private val session = MutableStateFlow(firstSession)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<TableUiState> =
        session
            .flatMapLatest { current ->
                val state = current?.state ?: flowOf(SessionState.Idle)
                combine(state, current?.invite ?: flowOf(null)) { now, invite -> now.toUiState(invite) }
            }.stateIn(viewModelScope, SharingStarted.Eagerly, currentState().toUiState(session.value?.invite?.value))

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

    private fun SessionState.toUiState(invite: Invite?): TableUiState {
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
            actionLabel = if (isJoined) "Leave" else startLabel(),
            endReason = (this as? SessionState.Ended)?.reason,
            invite = invite?.let { InviteUiState(InvitePayload.encode(it), "QR code to join this table") },
        )
    }

    private fun startLabel() =
        when (role) {
            TableRole.HOST -> "Host a table"
            TableRole.GUEST -> "Join"
        }
}
