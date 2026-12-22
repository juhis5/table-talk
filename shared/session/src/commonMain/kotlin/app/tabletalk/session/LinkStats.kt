package app.tabletalk.session

import app.tabletalk.roster.ParticipantId

/** How well each voice is arriving at this phone, for the debug overlay. */
data class LinkStats(
    val senders: List<SenderStats> = emptyList(),
)

/** One other participant's voice as it arrives here. */
data class SenderStats(
    val id: ParticipantId,
    /** Packets lost since this voice was first heard, or since its sender started over. */
    val lossPercent: Int,
    /** Audio held in this sender's jitter buffer. */
    val jitterBufferMs: Int,
    /**
     * Estimated: the sender's capture frame (assumed), the jitter buffer depth and this phone's
     * unplayed output; network transit isn't measured.
     */
    val latencyMs: Int,
)
