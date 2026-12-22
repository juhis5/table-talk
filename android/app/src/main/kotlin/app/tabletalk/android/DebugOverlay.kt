package app.tabletalk.android

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.tabletalk.design.Tokens
import app.tabletalk.table.LinkStatsUiState

/** The connection and how each voice is arriving, for debug builds. */
@Composable
fun DebugOverlay(
    stats: LinkStatsUiState,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Tokens.spaceMd)) {
        Text(stats.connectionLabel, style = MaterialTheme.typography.bodyLarge)
        for (sender in stats.senders) {
            Text("${sender.name}: ${sender.summary}", style = MaterialTheme.typography.bodyLarge)
        }
    }
}
