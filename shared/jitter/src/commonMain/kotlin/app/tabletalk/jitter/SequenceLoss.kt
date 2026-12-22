package app.tabletalk.jitter

import app.tabletalk.protocol.Packet
import app.tabletalk.protocol.PacketHeader
import kotlin.math.roundToInt

/**
 * Counts one sender's packet loss as RFC 3550 does: expected is the highest sequence number,
 * extended past each wrap, minus the first, plus one, and lost is expected minus received, never
 * below zero.
 *
 * A packet belongs to the stream being counted when its timestamp is within [config]'s max depth of
 * what its sequence number predicts from the highest packet. Then a late one counts as received and
 * a gap ahead as lost. Any other packet means the sender started over, and so does the count. A gap
 * of half the sequence range or more (about 5 minutes at 10 ms frames) can't be told from a restart,
 * so it starts the count over instead of counting the outage.
 *
 * Duplicates count as received, as in the RFC. Not thread-safe.
 */
class SequenceLoss(
    private val config: JitterConfig,
) {
    private var highest: PacketHeader? = null

    /** Packets given to [add] since the count last started over. */
    var received = 0L
        private set

    /** Packets the sender sent from the first one counted to the latest. */
    var expected = 0L
        private set

    /** The share of [expected] that never arrived, rounded to a whole percent; 0 before any packet. */
    val lossPercent: Int
        get() = if (expected == 0L) 0 else (maxOf(expected - received, 0) * 100.0 / expected).roundToInt()

    /** Counts [packet], whether or not the jitter buffer kept it. */
    fun add(packet: Packet) {
        val header = packet.header
        val latest = highest
        if (latest == null || startsOver(latest, header)) {
            highest = header
            received = 1
            expected = 1
            return
        }
        val ahead = sequenceDistance(latest.sequenceNumber, header.sequenceNumber)
        if (ahead > 0) {
            highest = header
            expected += ahead
        }
        received++
    }

    private fun startsOver(
        latest: PacketHeader,
        header: PacketHeader,
    ) = config.isTimestampInconsistent(
        latest.sequenceNumber,
        latest.timestampSamples,
        header.sequenceNumber,
        header.timestampSamples,
    )
}
