package app.tabletalk.roster

import kotlin.jvm.JvmInline

/** Identifies a participant for the length of a table; stable across renames. */
@JvmInline
value class ParticipantId(
    val value: String,
) {
    init {
        require(value.isNotBlank()) { "A participant id can't be blank" }
    }
}

/** A person at the table, shown to the others by [name]. */
data class Participant(
    val id: ParticipantId,
    val name: String,
) {
    init {
        require(name.isNotBlank()) { "A participant name can't be blank" }
    }
}
