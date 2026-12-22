package app.tabletalk.jitter

import app.tabletalk.protocol.Packet
import kotlin.math.abs

/** Timestamps count samples at 48 kHz (docs/PROTOCOL.md, packet header). */
private const val SAMPLES_PER_MS = 48

/**
 * How a [JitterBuffer] is tuned. All depths are measured choices (ADR 0015), so the caller sets
 * them. [targetDepthMs] is how much audio to hold before playout starts. [maxDepthMs] is the most
 * to hold: past it the earliest frames are dropped so latency comes back down, and a packet this
 * far from the playout position is taken as a sender restart. [frameDurationMs] is the audio in
 * one frame, which is also the playout tick.
 */
data class JitterConfig(
    val targetDepthMs: Int,
    val maxDepthMs: Int,
    val frameDurationMs: Int,
) {
    init {
        require(frameDurationMs > 0) { "Frame duration $frameDurationMs ms is not positive" }
        require(targetDepthMs >= frameDurationMs) {
            "Target depth $targetDepthMs ms is below the frame duration $frameDurationMs ms"
        }
        require(maxDepthMs >= targetDepthMs) { "Max depth $maxDepthMs ms is below target depth $targetDepthMs ms" }
        // Depth moves in whole frames, so playout starts at the first whole-frame span reaching the
        // target; the max-depth trim must leave room for that span.
        val startSpanMs = (targetDepthMs.toLong() + frameDurationMs - 1) / frameDurationMs * frameDurationMs
        require(maxDepthMs >= startSpanMs) {
            "Max depth $maxDepthMs ms is below the $startSpanMs ms span playout starts at"
        }
        // Restart and late checks compare positions on the wrapping counters, which order only
        // gaps under half a circle. A packet may land a max depth either side of the earliest held
        // frame, so the held frames can span twice the max depth.
        require(maxDepthMs / frameDurationMs <= MAX_SEQUENCE_GAP / 2) {
            "Max depth $maxDepthMs ms is more than ${MAX_SEQUENCE_GAP / 2} frames"
        }
        require(maxDepthMs.toLong() * SAMPLES_PER_MS <= MAX_TIMESTAMP_GAP) {
            "Max depth $maxDepthMs ms is more than $MAX_TIMESTAMP_GAP samples"
        }
    }

    /** The timestamp step between two consecutive frames. */
    val samplesPerFrame: Long get() = frameDurationMs.toLong() * SAMPLES_PER_MS
}

/**
 * Whether [timestamp] is more than the max depth from what [sequence] predicts, counting frame by
 * frame from the packet numbered [fromSequence] and stamped [fromTimestamp].
 */
internal fun JitterConfig.isTimestampInconsistent(
    fromSequence: Int,
    fromTimestamp: Long,
    sequence: Int,
    timestamp: Long,
): Boolean {
    val predicted = fromTimestamp + sequenceDistance(fromSequence, sequence) * samplesPerFrame
    return abs(timestampDistance(predicted, timestamp)) > maxDepthMs.toLong() * SAMPLES_PER_MS
}

/** What [JitterBuffer.add] did with a packet. */
sealed interface AddResult {
    /** The packet is held for playout. */
    data object Accepted : AddResult

    /** A packet with the same sequence number is already held. */
    data object Duplicate : AddResult

    /** The packet's slot has already played, so it is dropped. */
    data object Late : AddResult

    /**
     * The packet is far from the playout position in sequence or timestamp, so the sender restarted
     * or jumped. The buffer dropped what it held and is filling again from this packet. The caller
     * may want to reset that sender's decoder.
     */
    data object Restarted : AddResult
}

/** What [JitterBuffer.poll] gives for one playout tick. */
sealed interface PlayoutResult {
    /** The next frame's Opus [payload]. */
    class Frame(
        val payload: ByteArray,
    ) : PlayoutResult

    /** This slot's frame never arrived, so the decoder conceals it. */
    data object Missing : PlayoutResult

    /** Nothing to play: still filling to the target depth. */
    data object Waiting : PlayoutResult
}

/**
 * Holds one sender's frames, puts them back in sequence order and hands them out one per [poll].
 *
 * The caller keeps one buffer per sender and calls [poll] once per frame duration. The buffer has
 * no clock. [add] and [poll] both run on the shared code's audio-processing thread, never the
 * real-time audio callback (ADR 0014). The buffer is not thread-safe, so the caller serialises calls.
 */
class JitterBuffer(
    private val config: JitterConfig,
) {
    private sealed interface State {
        /**
         * Collecting frames until the span covers the target depth. [played] is the first slot that
         * has not played, so earlier slots stay late; null after a restart, when no slot has.
         */
        data class Filling(
            val played: Int?,
        ) : State

        /** Handing out slots; [emptyMisses] counts the slots in a row that found the buffer empty. */
        data class Playing(
            val next: Int,
            val emptyMisses: Int,
        ) : State
    }

    private val held = HashMap<Int, ByteArray>()
    private var state: State = State.Filling(played = null)
    private var lastSequence = 0
    private var lastTimestamp = 0L
    private var seenAny = false

    /** The audio held, in ms: from the earliest to the latest held frame, both included. 0 when empty. */
    val depthMs: Int
        // add trims the span to the max depth before it returns, so it fits in an Int here.
        get() = heldSpanMs().toInt()

    /** Holds [packet] for playout, or says why it was dropped. */
    fun add(packet: Packet): AddResult {
        val sequence = packet.header.sequenceNumber
        val timestamp = packet.header.timestampSamples
        val firstOpen =
            when (val current = state) {
                is State.Playing -> current.next
                is State.Filling -> current.played
            }
        return when {
            isRestart(sequence, timestamp) -> {
                held.clear()
                state = State.Filling(played = null)
                hold(sequence, packet)
                AddResult.Restarted
            }

            firstOpen != null && sequenceDistance(firstOpen, sequence) < 0 -> {
                AddResult.Late
            }

            held.containsKey(sequence) -> {
                AddResult.Duplicate
            }

            else -> {
                hold(sequence, packet)
                dropEarliestPastMaxDepth()
                if (held.containsKey(sequence)) AddResult.Accepted else AddResult.Late
            }
        }
    }

    /** Takes the next slot's result; call once per frame duration. */
    fun poll(): PlayoutResult =
        when (val current = state) {
            is State.Filling -> pollFilling()
            is State.Playing -> pollPlaying(current)
        }

    private fun pollFilling(): PlayoutResult {
        if (held.isEmpty() || heldSpanMs() < config.targetDepthMs) return PlayoutResult.Waiting
        return pollPlaying(State.Playing(earliestHeld(), emptyMisses = 0))
    }

    private fun pollPlaying(current: State.Playing): PlayoutResult {
        val frame = held.remove(current.next)
        val following = nextSequence(current.next)
        return when {
            frame != null -> {
                state = State.Playing(following, emptyMisses = 0)
                PlayoutResult.Frame(frame)
            }

            held.isNotEmpty() -> {
                state = State.Playing(following, emptyMisses = 0)
                PlayoutResult.Missing
            }

            current.emptyMisses.toLong() * config.frameDurationMs >= config.targetDepthMs -> {
                state = State.Filling(played = current.next)
                PlayoutResult.Waiting
            }

            else -> {
                state = State.Playing(following, current.emptyMisses + 1)
                PlayoutResult.Missing
            }
        }
    }

    private fun hold(
        sequence: Int,
        packet: Packet,
    ) {
        val timestamp = packet.header.timestampSamples
        held[sequence] = packet.payload
        lastSequence = sequence
        lastTimestamp = timestamp
        seenAny = true
    }

    // The sender restarted or jumped when the packet is more than the max depth from the playout
    // position, or when its timestamp is more than the max depth from what its sequence predicts.
    private fun isRestart(
        sequence: Int,
        timestamp: Long,
    ): Boolean = seenAny && (isFarFromPlayout(sequence) || isFarFromLastHeld(sequence, timestamp))

    private fun isFarFromPlayout(sequence: Int): Boolean {
        val position =
            when (val current = state) {
                is State.Playing -> current.next
                is State.Filling -> current.played ?: if (held.isEmpty()) lastSequence else earliestHeld()
            }
        return abs(sequenceDistance(position, sequence)).toLong() * config.frameDurationMs > config.maxDepthMs
    }

    private fun isFarFromLastHeld(
        sequence: Int,
        timestamp: Long,
    ) = config.isTimestampInconsistent(lastSequence, lastTimestamp, sequence, timestamp)

    // Skips playout ahead past the dropped frames, so a dropped slot is not also called missing.
    private fun dropEarliestPastMaxDepth() {
        if (heldSpanMs() <= config.maxDepthMs) return
        while (heldSpanMs() > config.maxDepthMs) held.remove(earliestHeld())
        val playing = state as? State.Playing ?: return
        state = playing.copy(next = earliestHeld())
    }

    private fun heldSpanMs(): Long {
        if (held.isEmpty()) return 0
        val latest = held.keys.minWith { a, b -> sequenceDistance(a, b) }
        return (sequenceDistance(earliestHeld(), latest) + 1).toLong() * config.frameDurationMs
    }

    // Half-range comparison is consistent while the held frames span less than half a circle.
    private fun earliestHeld(): Int = held.keys.minWith { a, b -> sequenceDistance(b, a) }
}
