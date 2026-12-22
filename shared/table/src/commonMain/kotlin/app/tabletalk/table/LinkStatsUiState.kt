package app.tabletalk.table

import app.tabletalk.session.LinkStats
import app.tabletalk.session.SessionState

/** What the debug overlay shows; both apps render the same numbers and strings. */
data class LinkStatsUiState(
    val connectionLabel: String,
    val senders: List<SenderLinkUiState>,
)

/** One other participant's voice; the numbers are those of [app.tabletalk.session.SenderStats]. */
data class SenderLinkUiState(
    /** The participant's name, or their sender id when the roster doesn't list them. */
    val name: String,
    val lossPercent: Int,
    val jitterBufferMs: Int,
    /** Estimated, and without the time on the network. */
    val latencyMs: Int,
) {
    /** The numbers as the overlay's one line of text. */
    val summary: String
        get() = "Loss $lossPercent% · Buffer $jitterBufferMs ms · Latency about $latencyMs ms"
}

internal fun linkStatsUiState(
    state: SessionState,
    stats: LinkStats,
): LinkStatsUiState {
    val names =
        (state as? SessionState.Active)
            ?.roster
            ?.participants
            ?.associate { it.id to it.name }
            .orEmpty()
    return LinkStatsUiState(
        connectionLabel = state.connectionLabel(),
        senders =
            stats.senders.map {
                SenderLinkUiState(names[it.id] ?: it.id.value, it.lossPercent, it.jitterBufferMs, it.latencyMs)
            },
    )
}

private fun SessionState.connectionLabel() =
    when (this) {
        SessionState.Idle -> "Not connected"

        SessionState.Connecting -> "Connecting"

        // The local stand-in table is Active before this phone has a seat.
        is SessionState.Active -> if (ownId in roster) "Connected" else "Not connected"

        is SessionState.Ended -> "Ended"
    }
