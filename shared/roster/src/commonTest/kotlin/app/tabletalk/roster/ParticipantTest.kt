package app.tabletalk.roster

import kotlin.test.Test
import kotlin.test.assertFailsWith

class ParticipantTest {
    @Test
    fun rejectsBlankName() {
        assertFailsWith<IllegalArgumentException> { Participant(ParticipantId("a"), "  ") }
    }

    @Test
    fun rejectsBlankId() {
        assertFailsWith<IllegalArgumentException> { ParticipantId("") }
    }
}
