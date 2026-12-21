package app.tabletalk.jitter

import app.tabletalk.protocol.Packet
import app.tabletalk.protocol.PacketHeader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class JitterBufferTest {
    private val frameSamples = 480L

    private fun packet(
        sequence: Int,
        timestamp: Long = sequence * frameSamples,
    ): Packet {
        val header = PacketHeader(senderId = 1, sequenceNumber = sequence, timestampSamples = timestamp)
        return Packet(header, byteArrayOf(sequence.toByte()))
    }

    private fun buffer(
        targetDepthMs: Int = 20,
        maxDepthMs: Int = 100,
    ) = JitterBuffer(JitterConfig(targetDepthMs = targetDepthMs, maxDepthMs = maxDepthMs, frameDurationMs = 10))

    private fun JitterBuffer.fill(vararg sequences: Int) = sequences.forEach { add(packet(it)) }

    private fun JitterBuffer.drain(ticks: Int): List<PlayoutResult> = List(ticks) { poll() }

    private fun frame(sequence: Int) = PlayoutResult.Frame(byteArrayOf(sequence.toByte()))

    private fun assertPlayout(
        expected: List<PlayoutResult>,
        actual: List<PlayoutResult>,
    ) {
        assertEquals(expected.size, actual.size)
        expected.zip(actual).forEach { (e, a) ->
            if (e is PlayoutResult.Frame) {
                assertTrue(e.payload.contentEquals((a as PlayoutResult.Frame).payload), "expected $e got $a")
            } else {
                assertEquals(e, a)
            }
        }
    }

    @Test
    fun putsReorderedFramesBackInOrder() {
        val buffer = buffer(targetDepthMs = 30)

        buffer.fill(11, 10, 12)

        assertPlayout(listOf(frame(10), frame(11), frame(12)), buffer.drain(3))
    }

    @Test
    fun acceptsTheFirstUnplayedSlotAfterARefillWhenMaxIsCloseToTarget() {
        val buffer = buffer(targetDepthMs = 20, maxDepthMs = 20)
        buffer.fill(0, 1)
        buffer.drain(5)

        assertEquals(AddResult.Late, buffer.add(packet(3)))
        assertEquals(AddResult.Accepted, buffer.add(packet(4)))
    }

    @Test
    fun aDelayedPlayedSlotStaysLateWhileRefillingAheadOfIt() {
        val buffer = buffer(targetDepthMs = 20, maxDepthMs = 100)
        buffer.fill(1, 2)
        buffer.drain(5)
        assertEquals(AddResult.Accepted, buffer.add(packet(14)))

        assertEquals(AddResult.Late, buffer.add(packet(3)))
        assertEquals(10, buffer.depthMs)
    }

    @Test
    fun dropsADuplicate() {
        val buffer = buffer()

        assertEquals(AddResult.Accepted, buffer.add(packet(1)))
        assertEquals(AddResult.Duplicate, buffer.add(packet(1)))
        assertEquals(10, buffer.depthMs)
    }

    @Test
    fun signalsALostFrameAtItsPlayoutSlot() {
        val buffer = buffer()

        buffer.fill(1, 3)

        assertPlayout(listOf(frame(1), PlayoutResult.Missing, frame(3)), buffer.drain(3))
    }

    @Test
    fun keepsOrderAcrossTheSequenceAndTimestampWraps() {
        val buffer = buffer(targetDepthMs = 40)
        val start = 0xFFFFFFFFL - frameSamples + 1

        buffer.add(packet(0, timestamp = (start + frameSamples) and 0xFFFFFFFFL))
        buffer.add(packet(65534, timestamp = start - frameSamples))
        buffer.add(packet(1, timestamp = (start + 2 * frameSamples) and 0xFFFFFFFFL))
        buffer.add(packet(65535, timestamp = start))

        assertPlayout(listOf(frame(65534), frame(65535), frame(0), frame(1)), buffer.drain(4))
    }

    @Test
    fun restartsWhenATimestampDoesNotMatchItsSequenceDistance() {
        val buffer = buffer(targetDepthMs = 10)
        val last = 0xFFFFFFFFL - frameSamples + 1

        buffer.add(packet(65535, timestamp = last))

        assertEquals(AddResult.Accepted, buffer.add(packet(0, timestamp = (last + frameSamples) and 0xFFFFFFFFL)))
        assertEquals(AddResult.Restarted, buffer.add(packet(1, timestamp = 1_000_000L)))
        assertEquals(10, buffer.depthMs)
    }

    @Test
    fun dropsAFrameThatArrivesAfterItsSlot() {
        val buffer = buffer()
        buffer.fill(1, 3)
        buffer.drain(2)

        assertEquals(AddResult.Late, buffer.add(packet(2)))
        assertEquals(AddResult.Late, buffer.add(packet(1)))
        assertPlayout(listOf(frame(3)), buffer.drain(1))
    }

    @Test
    fun dropsAFrameForASlotThatPlayedBeforeAnUnderrun() {
        val buffer = buffer(targetDepthMs = 20)
        buffer.fill(1, 2)
        buffer.drain(5)

        assertEquals(AddResult.Late, buffer.add(packet(2)))
        assertEquals(AddResult.Late, buffer.add(packet(4)))
        assertEquals(AddResult.Accepted, buffer.add(packet(5)))
    }

    @Test
    fun acceptsAnyFrameAfterARestartReset() {
        val buffer = buffer(targetDepthMs = 20, maxDepthMs = 100)
        buffer.fill(1, 2)
        buffer.drain(5)

        assertEquals(AddResult.Restarted, buffer.add(packet(40)))
        assertEquals(AddResult.Accepted, buffer.add(packet(39)))
    }

    @Test
    fun dropsAFrameThatFallsBehindTheMaxDepthWindow() {
        val buffer = buffer(targetDepthMs = 20, maxDepthMs = 50)
        buffer.fill(10, 11, 12, 13, 14)

        assertEquals(AddResult.Late, buffer.add(packet(8)))
        assertEquals(50, buffer.depthMs)
    }

    @Test
    fun reportsDepthAsTheSpanOfTheFramesHeld() {
        val buffer = buffer(targetDepthMs = 30)

        assertEquals(0, buffer.depthMs)
        buffer.fill(1, 2, 3)
        assertEquals(30, buffer.depthMs)
        buffer.poll()
        assertEquals(20, buffer.depthMs)
        buffer.fill(6)
        assertEquals(50, buffer.depthMs)
    }

    @Test
    fun startsPlayoutOnceTheSpanCoversTheTargetDepth() {
        val buffer = buffer(targetDepthMs = 30)

        buffer.fill(1, 2)
        assertEquals(PlayoutResult.Waiting, buffer.poll())
        buffer.fill(4)
        assertPlayout(listOf(frame(1), frame(2), PlayoutResult.Missing, frame(4)), buffer.drain(4))
    }

    @Test
    fun startsOnASpanEvenWithFewFrames() {
        val buffer = buffer(targetDepthMs = 30)

        buffer.fill(1, 3)

        assertPlayout(listOf(frame(1), PlayoutResult.Missing, frame(3)), buffer.drain(3))
    }

    @Test
    fun concealsAnEmptySlotOnceStarted() {
        val buffer = buffer(targetDepthMs = 20)
        buffer.fill(1, 2)

        assertPlayout(listOf(frame(1), frame(2), PlayoutResult.Missing), buffer.drain(3))
        assertEquals(AddResult.Late, buffer.add(packet(3)))
        assertEquals(AddResult.Accepted, buffer.add(packet(5)))
        assertPlayout(listOf(PlayoutResult.Missing, frame(5)), buffer.drain(2))
    }

    @Test
    fun goesBackToFillingAfterTheBufferStaysEmptyForTheTargetDepth() {
        val buffer = buffer(targetDepthMs = 20)
        buffer.fill(1, 2)
        buffer.drain(2)

        assertPlayout(listOf(PlayoutResult.Missing, PlayoutResult.Missing, PlayoutResult.Waiting), buffer.drain(3))
        buffer.fill(7)
        assertEquals(PlayoutResult.Waiting, buffer.poll())
        buffer.fill(8)
        assertPlayout(listOf(frame(7), frame(8)), buffer.drain(2))
    }

    @Test
    fun anEmptyRunRestartsWhenAFrameArrivesInBetween() {
        val buffer = buffer(targetDepthMs = 20)
        buffer.fill(1, 2)
        buffer.drain(3)
        buffer.fill(4)

        val expected = listOf(frame(4), PlayoutResult.Missing, PlayoutResult.Missing, PlayoutResult.Waiting)
        assertPlayout(expected, buffer.drain(4))
    }

    @Test
    fun restartsOnAPacketFarAhead() {
        val buffer = buffer(targetDepthMs = 20, maxDepthMs = 100)
        buffer.fill(1, 2)
        buffer.poll()

        assertEquals(AddResult.Restarted, buffer.add(packet(20)))
        assertEquals(10, buffer.depthMs)
        assertEquals(PlayoutResult.Waiting, buffer.poll())
        buffer.fill(21)
        assertPlayout(listOf(frame(20), frame(21)), buffer.drain(2))
    }

    @Test
    fun acceptsATimestampExactlyTheMaxDepthOffItsSequenceDistance() {
        // Max depth 100 ms is 4800 samples.
        for (offset in listOf(4800L, -4800L)) {
            val buffer = buffer(targetDepthMs = 20, maxDepthMs = 100)
            buffer.add(packet(1, timestamp = 10_000L))

            assertEquals(AddResult.Accepted, buffer.add(packet(2, timestamp = 10_000L + frameSamples + offset)))
        }
        for (offset in listOf(4801L, -4801L)) {
            val buffer = buffer(targetDepthMs = 20, maxDepthMs = 100)
            buffer.add(packet(1, timestamp = 10_000L))

            assertEquals(AddResult.Restarted, buffer.add(packet(2, timestamp = 10_000L + frameSamples + offset)))
        }
    }

    @Test
    fun acceptsAPacketExactlyTheMaxDepthAheadAndBehind() {
        val buffer = buffer(targetDepthMs = 20, maxDepthMs = 100)
        buffer.fill(20, 21)
        buffer.poll()

        assertEquals(AddResult.Late, buffer.add(packet(11)))
        assertEquals(AddResult.Accepted, buffer.add(packet(31)))
        assertEquals(AddResult.Restarted, buffer.add(packet(42)))
    }

    @Test
    fun restartsOnAPacketFarBehind() {
        val buffer = buffer(targetDepthMs = 10, maxDepthMs = 100)
        buffer.fill(100, 101)
        buffer.poll()

        assertEquals(AddResult.Late, buffer.add(packet(91)))
        assertEquals(AddResult.Restarted, buffer.add(packet(88)))
        assertPlayout(listOf(frame(88)), buffer.drain(1))
    }

    @Test
    fun dropsTheEarliestFramesWhenTheSpanPassesTheMaxDepth() {
        val buffer = buffer(targetDepthMs = 20, maxDepthMs = 50)
        buffer.fill(1, 2)
        buffer.poll()
        buffer.fill(3, 4, 5, 6)
        assertEquals(50, buffer.depthMs)

        assertEquals(AddResult.Accepted, buffer.add(packet(7)))

        assertEquals(50, buffer.depthMs)
        assertPlayout(listOf(frame(3), frame(4)), buffer.drain(2))
    }

    @Test
    fun acceptsATimestampThatWrapsPastHalfTheCircleFromTheLastOne() {
        val config = JitterConfig(targetDepthMs = 10_000, maxDepthMs = 44_739_242, frameDurationMs = 10_000)
        val buffer = JitterBuffer(config)
        buffer.add(packet(0, timestamp = 0L))
        buffer.poll()

        assertEquals(AddResult.Accepted, buffer.add(packet(4474, timestamp = 4474 * 480_000L)))
    }

    @Test
    fun rejectsAConfigThatCannotWork() {
        JitterConfig(targetDepthMs = 10, maxDepthMs = 10, frameDurationMs = 10)
        assertFailsWith<IllegalArgumentException> { JitterConfig(-1, 10, 10) }
        assertFailsWith<IllegalArgumentException> { JitterConfig(0, 10, 10) }
        assertFailsWith<IllegalArgumentException> { JitterConfig(9, 10, 10) }
        assertFailsWith<IllegalArgumentException> { JitterConfig(20, 10, 10) }
        assertFailsWith<IllegalArgumentException> { JitterConfig(10, 9, 10) }
        assertFailsWith<IllegalArgumentException> { JitterConfig(0, 10, 0) }
        assertFailsWith<IllegalArgumentException> { JitterConfig(25, 25, 10) }
        assertFailsWith<IllegalArgumentException> { JitterConfig(Int.MAX_VALUE, Int.MAX_VALUE, 10) }
        JitterConfig(targetDepthMs = 25, maxDepthMs = 30, frameDurationMs = 10)
        JitterConfig(targetDepthMs = 10, maxDepthMs = 163_830, frameDurationMs = 10)
        assertFailsWith<IllegalArgumentException> { JitterConfig(10, 163_840, 10) }
        JitterConfig(targetDepthMs = 10_000, maxDepthMs = 44_739_242, frameDurationMs = 10_000)
        assertFailsWith<IllegalArgumentException> { JitterConfig(10_000, 44_739_243, 10_000) }
    }
}
