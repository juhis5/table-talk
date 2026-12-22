package app.tabletalk.jitter

import kotlin.test.Test
import kotlin.test.assertEquals

class SequenceLossTest {
    private fun lossAfter(vararg sequences: Int) = SequenceLoss().apply { sequences.forEach(::add) }

    private fun assertCounts(
        received: Long,
        expected: Long,
        percent: Int,
        loss: SequenceLoss,
    ) {
        assertEquals(listOf(received, expected, percent.toLong()), loss.counts())
    }

    private fun SequenceLoss.counts() = listOf(received, expected, lossPercent.toLong())

    @Test
    fun nothingIsLostBeforeTheFirstPacket() = assertCounts(0, 0, 0, SequenceLoss())

    @Test
    fun countsTheGapsInAKnownPattern() = assertCounts(7, 10, 30, lossAfter(100, 101, 103, 104, 107, 108, 109))

    @Test
    fun roundsToTheNearestPercent() = assertCounts(2, 3, 33, lossAfter(1, 3))

    @Test
    fun countsAcrossTheWrap() = assertCounts(4, 6, 33, lossAfter(65533, 65535, 0, 2))

    @Test
    fun aReorderedPacketFillsItsGap() = assertCounts(3, 3, 0, lossAfter(5, 7, 6))

    @Test
    fun duplicatesNeverMakeLossNegative() = assertCounts(4, 2, 0, lossAfter(5, 6, 6, 6))

    @Test
    fun aPacketOlderThanTheFirstDoesNotExtendTheRange() = assertCounts(3, 3, 0, lossAfter(10, 8, 12))

    @Test
    fun aForwardJumpAtARestartCountsAsLoss() {
        val loss = lossAfter(0, 1)

        loss.restartAt(20)

        assertCounts(3, 21, 86, loss)
    }

    @Test
    fun aRestartThatDoesNotMoveForwardStartsOver() {
        listOf(500, 3).forEach { sequence ->
            val loss = lossAfter(498, 500)

            loss.restartAt(sequence)
            loss.add(sequence + 2)

            assertCounts(2, 3, 33, loss)
        }
    }
}
