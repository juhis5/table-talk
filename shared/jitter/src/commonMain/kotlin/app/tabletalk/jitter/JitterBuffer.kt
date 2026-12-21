package app.tabletalk.jitter

import app.tabletalk.protocol.Packet

private const val SEQUENCE_MASK = 0xFFFF

/**
 * How a [JitterBuffer] is tuned. [targetDepthMs] is how much audio to hold before playout starts and
 * is a measured choice (ADR 0015), so the caller sets it. [frameDurationMs] is the audio in one
 * frame, which is also the playout tick.
 */
data class JitterConfig(
    val targetDepthMs: Int,
    val frameDurationMs: Int = DEFAULT_FRAME_DURATION_MS,
) {
    init {
        require(targetDepthMs >= 0) { "Target depth $targetDepthMs ms is negative" }
        require(frameDurationMs > 0) { "Frame duration $frameDurationMs ms is not positive" }
    }

    companion object {
        /** 480 samples at 48 kHz. */
        const val DEFAULT_FRAME_DURATION_MS = 10
    }
}

/** What [JitterBuffer.add] did with a packet. */
sealed interface AddResult {
    /** The packet is held for playout. */
    data object Accepted : AddResult

    /** A packet with the same sequence number is already held. */
    data object Duplicate : AddResult

    /** The packet's slot has already played, so it is dropped. */
    data object Late : AddResult
}

/** What [JitterBuffer.poll] gives for one playout tick. */
sealed interface PlayoutResult {
    /** The next frame's Opus [payload]. */
    class Frame(
        val payload: ByteArray,
    ) : PlayoutResult

    /** This slot's frame never arrived, so the decoder conceals it. */
    data object Missing : PlayoutResult

    /** Nothing to play yet: still filling to the target depth, or empty. */
    data object Waiting : PlayoutResult
}

/**
 * Holds one sender's frames, puts them back in sequence order and hands them out one per [poll].
 *
 * The caller keeps one buffer per sender and calls [poll] once per frame duration. The buffer has
 * no clock. Not thread-safe.
 */
class JitterBuffer(
    private val config: JitterConfig,
) {
    private val held = HashMap<Int, ByteArray>()
    private var nextSequence = -1
    private var playing = false

    /** The audio held, in ms: one frame duration per frame. */
    val depthMs: Int get() = held.size * config.frameDurationMs

    /** Holds [packet] for playout, or says why it was dropped. */
    fun add(packet: Packet): AddResult {
        val sequence = packet.header.sequenceNumber
        return when {
            playing && sequenceDistance(nextSequence, sequence) < 0 -> {
                AddResult.Late
            }

            held.containsKey(sequence) -> {
                AddResult.Duplicate
            }

            else -> {
                held[sequence] = packet.payload
                AddResult.Accepted
            }
        }
    }

    /** Takes the next slot's result; call once per frame duration. */
    fun poll(): PlayoutResult {
        if (!playing) {
            if (held.isEmpty() || depthMs < config.targetDepthMs) return PlayoutResult.Waiting
            nextSequence = earliestHeld()
            playing = true
        }
        val payload = held.remove(nextSequence)
        return when {
            payload != null -> advance(PlayoutResult.Frame(payload))
            held.isEmpty() -> PlayoutResult.Waiting
            else -> advance(PlayoutResult.Missing)
        }
    }

    private fun advance(result: PlayoutResult): PlayoutResult {
        nextSequence = (nextSequence + 1) and SEQUENCE_MASK
        return result
    }

    // Half-range comparison is consistent while the held frames span less than half a circle.
    private fun earliestHeld(): Int = held.keys.minWith { a, b -> sequenceDistance(b, a) }
}
