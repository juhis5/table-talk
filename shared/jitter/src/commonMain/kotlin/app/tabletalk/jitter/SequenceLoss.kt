package app.tabletalk.jitter

import kotlin.math.roundToInt

/**
 * Counts one sender's packet loss from the sequence numbers that arrive, as RFC 3550 does:
 * expected is the highest sequence number, extended past each wrap, minus the first, plus one,
 * and lost is expected minus received, never below zero.
 *
 * Duplicates count as received, as in the RFC. Not thread-safe.
 */
class SequenceLoss {
    private var highest = 0

    /** Packets given to [add] and [restartAt] since the count last started over. */
    var received = 0L
        private set

    /** Packets the sender sent from the first one counted to the latest. */
    var expected = 0L
        private set

    /** The share of [expected] that never arrived, rounded to a whole percent; 0 before any packet. */
    val lossPercent: Int
        get() = if (expected == 0L) 0 else (maxOf(expected - received, 0) * 100.0 / expected).roundToInt()

    /** Counts the packet numbered [sequence], 0 to 65535. */
    fun add(sequence: Int) {
        if (received == 0L) {
            highest = sequence
            expected = 1
        } else {
            val ahead = sequenceDistance(highest, sequence)
            if (ahead > 0) {
                highest = sequence
                expected += ahead
            }
        }
        received++
    }

    /**
     * Counts the packet at which [JitterBuffer.add] reported [AddResult.Restarted]. A long outage
     * is reported that way too, so a jump forward counts the gap as lost. Otherwise the sender
     * started over, and so does the count.
     */
    fun restartAt(sequence: Int) {
        if (sequenceDistance(highest, sequence) <= 0) {
            received = 0
            expected = 0
        }
        add(sequence)
    }
}
