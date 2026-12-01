package app.tabletalk.roster

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class RosterTest {
    private val ana = Participant(ParticipantId("ana"), "Ana")
    private val ben = Participant(ParticipantId("ben"), "Ben")

    private fun seat(count: Int) = (1..count).map { Participant(ParticipantId("p$it"), "Person $it") }

    private fun fullRoster(limit: Int) = Roster(participants = seat(limit), limit = limit)

    @Test
    fun startsEmptyWithRoomForEight() {
        val roster = Roster()

        assertEquals(emptyList(), roster.participants)
        assertEquals(8, roster.limit)
    }

    @Test
    fun seatsAJoiningParticipantAfterTheOnesAlreadyThere() {
        val result = Roster().join(ana)
        val joined = assertIs<JoinResult.Joined>(result)

        assertEquals(listOf(ana), joined.roster.participants)
        assertEquals(listOf(ana, ben), (joined.roster.join(ben) as JoinResult.Joined).roster.participants)
    }

    @Test
    fun leavesTheOriginalRosterUntouchedWhenSomeoneJoins() {
        val roster = Roster()

        roster.join(ana)

        assertEquals(emptyList(), roster.participants)
    }

    @Test
    fun rejectsJoinWhenParticipantIsAlreadyAtTheTable() {
        val roster = (Roster().join(ana) as JoinResult.Joined).roster

        assertEquals(JoinResult.AlreadyJoined, roster.join(ana))
    }

    @Test
    fun treatsTheSameIdWithAnotherNameAsAlreadyJoined() {
        val roster = (Roster().join(ana) as JoinResult.Joined).roster

        assertEquals(JoinResult.AlreadyJoined, roster.join(ana.copy(name = "Ana B")))
    }

    @Test
    fun acceptsTheLastFreeSeat() {
        val roster = Roster(participants = seat(7), limit = 8)

        assertIs<JoinResult.Joined>(roster.join(ana))
    }

    @Test
    fun rejectsJoinWhenTableIsFull() {
        assertEquals(JoinResult.TableFull, fullRoster(limit = 8).join(ana))
    }

    @Test
    fun reportsAlreadyJoinedBeforeTableFullForSomeoneSeated() {
        val roster = fullRoster(limit = 2)

        assertEquals(JoinResult.AlreadyJoined, roster.join(roster.participants.first()))
    }

    @Test
    fun removesAParticipantWhoLeaves() {
        val roster = (Roster().join(ana) as JoinResult.Joined).roster

        assertEquals(emptyList(), roster.leave(ana.id).participants)
    }

    @Test
    fun keepsTheOthersInOrderWhenOneLeaves() {
        val (first, second, third) = seat(3)
        val roster = Roster(participants = listOf(first, second, third))

        assertEquals(listOf(first, third), roster.leave(second.id).participants)
    }

    @Test
    fun ignoresLeaveFromSomeoneNotAtTheTable() {
        val roster = Roster()

        assertEquals(roster, roster.leave(ana.id))
    }

    @Test
    fun freesASeatWhenSomeoneLeavesAFullTable() {
        val full = fullRoster(limit = 2)

        assertIs<JoinResult.Joined>(full.leave(full.participants.first().id).join(ana))
    }

    @Test
    fun reportsWhoIsSeated() {
        val roster = Roster(participants = listOf(ana))

        assertTrue(ana.id in roster)
        assertFalse(ben.id in roster)
    }

    @Test
    fun allowsATableWithASingleSeat() {
        assertEquals(1, Roster(limit = 1).limit)
    }

    @Test
    fun rejectsALimitBelowOne() {
        assertFailsWith<IllegalArgumentException> { Roster(limit = 0) }
    }

    @Test
    fun rejectsMoreParticipantsThanTheLimit() {
        assertFailsWith<IllegalArgumentException> { Roster(participants = seat(3), limit = 2) }
    }

    @Test
    fun rejectsTwoParticipantsWithTheSameId() {
        assertFailsWith<IllegalArgumentException> { Roster(participants = listOf(ana, ana)) }
    }

    // TAB-17 probe: a deliberate failure to prove the kotlin gate. Removed after the run.
    @Test
    fun failsOnPurpose() {
        kotlin.test.assertEquals(1, 2)
    }
}
