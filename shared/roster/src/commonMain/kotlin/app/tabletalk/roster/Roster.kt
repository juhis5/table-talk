package app.tabletalk.roster

/** Why a [Roster.join] did or didn't seat someone. */
sealed interface JoinResult {
    /** The participant is seated; [roster] is the table after they joined. */
    data class Joined(
        val roster: Roster,
    ) : JoinResult

    /** A participant with the same id is already seated. */
    data object AlreadyJoined : JoinResult

    /** Every seat is taken. */
    data object TableFull : JoinResult
}

/**
 * The participants at a table, in the order they joined, with at most [limit] seats.
 *
 * Immutable: [join] and [leave] return a new roster and never change this one.
 */
data class Roster(
    val participants: List<Participant> = emptyList(),
    val limit: Int = DEFAULT_LIMIT,
) {
    init {
        require(limit >= 1) { "A table needs at least one seat, got $limit" }
        require(participants.size <= limit) { "${participants.size} participants don't fit in $limit seats" }
        require(participants.map { it.id }.toSet().size == participants.size) { "Participant ids must be unique" }
    }

    operator fun contains(id: ParticipantId): Boolean = participants.any { it.id == id }

    /** Seats [participant], unless their id is already seated or the table is full. */
    fun join(participant: Participant): JoinResult =
        when {
            participant.id in this -> JoinResult.AlreadyJoined
            participants.size == limit -> JoinResult.TableFull
            else -> JoinResult.Joined(copy(participants = participants + participant))
        }

    /** Removes the participant with [id]; returns this roster if nobody has that id. */
    fun leave(id: ParticipantId): Roster = copy(participants = participants.filterNot { it.id == id })

    companion object {
        /** A live room seats 2-8 people (docs/research/PRIOR-ART.md). */
        const val DEFAULT_LIMIT = 8
    }
}
