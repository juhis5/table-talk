package app.tabletalk.session

import app.tabletalk.protocol.RosterEntry
import app.tabletalk.roster.Participant
import app.tabletalk.roster.ParticipantId
import app.tabletalk.roster.Roster

// docs/PROTOCOL.md, control messages.
private const val MAX_NAME_BYTES = 32
private const val UNNAMED = "Phone"

/** [name] cut at a character boundary to what a control message can carry. */
internal fun wireName(name: String): String {
    // The round trip replaces unpaired surrogates, which have no UTF-8 form.
    var cut = name.encodeToByteArray().decodeToString().trim()
    while (cut.encodeToByteArray().size > MAX_NAME_BYTES) {
        cut = cut.dropLast(if (cut.last().isLowSurrogate()) 2 else 1)
    }
    return cut.ifEmpty { UNNAMED }
}

/**
 * The state of a phone at the table listed by [entries]. Entries come off the network, so blank
 * names and repeated sender ids are dropped rather than trusted.
 */
internal fun activeState(
    ownSenderId: Int,
    entries: List<RosterEntry>,
): SessionState.Active {
    val participants =
        entries
            .filter { it.name.isNotBlank() }
            .distinctBy { it.senderId }
            .map { Participant(participantId(it.senderId), it.name) }
    val roster = Roster(participants, limit = maxOf(Roster.DEFAULT_LIMIT, participants.size))
    return SessionState.Active(roster, participantId(ownSenderId))
}

private fun participantId(senderId: Int) = ParticipantId(senderId.toString())
