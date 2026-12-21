package app.tabletalk.jitter

import app.tabletalk.protocol.Packet
import app.tabletalk.protocol.PacketHeader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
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

    private fun buffer(targetDepthMs: Int = 20) = JitterBuffer(JitterConfig(targetDepthMs = targetDepthMs))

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
    fun dropsAFrameThatArrivesAfterItsSlot() {
        val buffer = buffer()
        buffer.fill(1, 3)
        buffer.drain(2)

        assertEquals(AddResult.Late, buffer.add(packet(2)))
        assertEquals(AddResult.Late, buffer.add(packet(1)))
        assertIs<PlayoutResult.Frame>(buffer.poll())
    }

    @Test
    fun reportsDepthFromTheFramesHeld() {
        val buffer = buffer(targetDepthMs = 30)

        assertEquals(0, buffer.depthMs)
        buffer.fill(1, 2, 3)
        assertEquals(30, buffer.depthMs)
        buffer.poll()
        assertEquals(20, buffer.depthMs)
    }

    @Test
    fun waitsUntilTheTargetDepthIsHeldThenPlays() {
        val buffer = buffer(targetDepthMs = 30)

        buffer.fill(1, 2)
        assertEquals(PlayoutResult.Waiting, buffer.poll())
        buffer.fill(3)
        assertIs<PlayoutResult.Frame>(buffer.poll())
    }

    @Test
    fun waitsWhenEmptyAfterPlayStartedWithoutCallingItLoss() {
        val buffer = buffer(targetDepthMs = 10)
        buffer.fill(1)
        buffer.poll()

        assertEquals(PlayoutResult.Waiting, buffer.poll())
        assertEquals(AddResult.Accepted, buffer.add(packet(2)))
        assertPlayout(listOf(frame(2)), buffer.drain(1))
    }

    @Test
    fun rejectsAConfigThatCannotWork() {
        JitterConfig(targetDepthMs = 0, frameDurationMs = 1)
        assertFailsWith<IllegalArgumentException> { JitterConfig(targetDepthMs = -1) }
        assertFailsWith<IllegalArgumentException> { JitterConfig(targetDepthMs = 0, frameDurationMs = 0) }
    }
}
