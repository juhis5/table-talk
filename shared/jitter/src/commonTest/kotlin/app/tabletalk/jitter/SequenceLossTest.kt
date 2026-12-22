package app.tabletalk.jitter

import app.tabletalk.protocol.Packet
import app.tabletalk.protocol.PacketHeader
import kotlin.test.Test
import kotlin.test.assertEquals

private const val FRAME_SAMPLES = 480L

class SequenceLossTest {
    private val loss = SequenceLoss(JitterConfig(targetDepthMs = 40, maxDepthMs = 120, frameDurationMs = 10))

    private fun add(
        sequence: Int,
        timestamp: Long = sequence * FRAME_SAMPLES,
    ) = loss.add(Packet(PacketHeader(1, sequence, timestamp), byteArrayOf()))

    private fun addAll(vararg sequences: Int) = sequences.forEach { add(it) }

    private fun assertCounts(
        received: Long,
        expected: Long,
        percent: Int,
    ) {
        assertEquals(received, loss.received, "received")
        assertEquals(expected, loss.expected, "expected")
        assertEquals(percent, loss.lossPercent, "loss percent")
    }

    @Test
    fun nothingIsLostBeforeTheFirstPacket() = assertCounts(0, 0, 0)

    @Test
    fun countsTheGapsInAKnownPattern() {
        addAll(100, 101, 103, 104, 107, 108, 109)

        assertCounts(7, 10, 30)
    }

    @Test
    fun roundsToTheNearestPercent() {
        addAll(1, 3)

        assertCounts(2, 3, 33)
    }

    @Test
    fun countsAcrossTheWrap() {
        listOf(65533, 65535, 65536, 65538).forEach { add(it and 0xFFFF, it * FRAME_SAMPLES) }

        assertCounts(4, 6, 33)
    }

    @Test
    fun aReorderedPacketFillsItsGap() {
        addAll(5, 7, 6)

        assertCounts(3, 3, 0)
    }

    @Test
    fun duplicatesNeverMakeLossNegative() {
        addAll(5, 6, 6, 6)

        assertCounts(4, 2, 0)
    }

    @Test
    fun aPacketOlderThanTheFirstDoesNotExtendTheRange() {
        addAll(10, 8, 12)

        assertCounts(3, 3, 0)
    }

    @Test
    fun aVeryLatePacketCountsAsReceivedAndLeavesTheRangeAlone() {
        (0..100).filter { it != 80 }.forEach { add(it) }

        addAll(80, 101)

        assertCounts(102, 102, 0)
    }

    @Test
    fun anOutageCountsAsLoss() {
        addAll(0, 1, 22)

        assertCounts(3, 23, 87)
    }

    @Test
    fun aRestartAtZeroStartsOverEvenWhenZeroIsAheadOnTheSequenceCircle() {
        add(40_000)

        add(0, timestamp = 0)
        add(2, timestamp = 2 * FRAME_SAMPLES)

        assertCounts(2, 3, 33)
    }

    @Test
    fun aTimestampWithinTheMaxDepthOfItsPredictionIsTheSameStream() {
        val maxDepthSamples = 120 * 48L
        add(10)

        add(11, timestamp = 11 * FRAME_SAMPLES + maxDepthSamples)

        assertCounts(2, 2, 0)
    }

    @Test
    fun aTimestampPastTheMaxDepthFromItsPredictionStartsOver() {
        listOf(500, 3, 501).forEach { sequence ->
            addAll(498, 500)

            add(sequence, timestamp = 1_000_000)

            assertCounts(1, 1, 0)
        }
    }
}
