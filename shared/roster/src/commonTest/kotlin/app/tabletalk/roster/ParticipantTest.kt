package app.tabletalk.roster

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ParticipantTest {
    @Test
    fun rejectsBlankName() {
        assertFailsWith<IllegalArgumentException> { Participant(ParticipantId("a"), "  ") }
    }

    @Test
    fun rejectsBlankId() {
        for (blank in listOf("", "  ")) {
            assertFailsWith<IllegalArgumentException> { ParticipantId(blank) }
        }
    }

    @Test
    fun keepsTheIdAndNameItWasGiven() {
        val participant = Participant(ParticipantId("ana"), "Ana")

        assertEquals("ana", participant.id.value)
        assertEquals("Ana", participant.name)
    }
}
