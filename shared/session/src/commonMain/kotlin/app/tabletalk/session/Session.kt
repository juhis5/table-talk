package app.tabletalk.session

import app.tabletalk.roster.ParticipantId
import app.tabletalk.roster.Roster
import app.tabletalk.transport.Invite
import kotlinx.coroutines.flow.StateFlow

/**
 * One phone's time at one table, from joining (or starting) it to leaving it. Once it is
 * [SessionState.Ended], joining again takes a new one.
 *
 * Call [start] and [leave] from one thread. They may return before their work is done; watch
 * [state] for the result.
 */
interface Session {
    val state: StateFlow<SessionState>

    /** Refreshed every 250 ms while audio runs; empty before that and once [SessionState.Ended]. */
    val stats: StateFlow<LinkStats>

    /** What guests need to join, while this phone hosts an open table; always null for a guest. */
    val invite: StateFlow<Invite?>

    /** Starts the table (host) or joins it (guest). Does nothing while running or once ended. */
    fun start()

    /** Ends the session and releases the link and the audio. */
    fun leave()
}

/** Where a [Session] is in its life. */
sealed interface SessionState {
    /** Not started. */
    data object Idle : SessionState

    /** Opening the table, or waiting for the host to welcome this phone. */
    data object Connecting : SessionState

    /** At the table: [roster] is who is there as this phone knows it, [ownId] is this phone. */
    data class Active(
        val roster: Roster,
        val ownId: ParticipantId,
    ) : SessionState

    /** Over. [reason] is text to show, or null when this phone left on purpose. */
    data class Ended(
        val reason: String?,
    ) : SessionState
}
