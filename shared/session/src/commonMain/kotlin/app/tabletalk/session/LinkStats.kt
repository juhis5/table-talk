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
    val jitterMs: Int,
    /**
     * Estimated: only the parts this phone can see, which are one frame of capture, [jitterMs] and
     * the audio still waiting for the speaker. Time on the network is left out, because measuring
     * it needs the two phones' clocks synchronised.
     */
    val latencyMs: Int,
)
