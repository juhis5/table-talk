package app.tabletalk.table

import app.tabletalk.roster.JoinResult
import app.tabletalk.roster.Participant
import app.tabletalk.roster.ParticipantId
import app.tabletalk.roster.Roster
import app.tabletalk.session.LinkStats
import app.tabletalk.session.Session
import app.tabletalk.session.SessionState
import app.tabletalk.transport.Invite
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

private val LOCAL_ID = ParticipantId("local")

/**
 * A table that exists only on this phone, for the apps until they have a transport and audio
 * adapter. A stand-in that bends the [Session] contract: it is never Idle or Ended, it is Active
 * with an empty seat before [start], and it can be started again after [leave].
 */
internal class LocalSession(
    private val deviceName: DeviceName,
    initialRoster: Roster,
) : Session {
    override val state = MutableStateFlow(SessionState.Active(initialRoster, LOCAL_ID))

    // Nothing is sent or received, so there is never anything to count.
    override val stats = MutableStateFlow(LinkStats())

    // No guest can reach this table.
    override val invite = MutableStateFlow<Invite?>(null)

    /** Seats this phone under its current name; does nothing if it is seated or the table is full. */
    override fun start() {
        state.update { current ->
            when (val result = current.roster.join(Participant(LOCAL_ID, deviceName.current()))) {
                is JoinResult.Joined -> current.copy(roster = result.roster)
                JoinResult.AlreadyJoined, JoinResult.TableFull -> current
            }
        }
    }

    override fun leave() {
        state.update { it.copy(roster = it.roster.leave(LOCAL_ID)) }
    }
}
