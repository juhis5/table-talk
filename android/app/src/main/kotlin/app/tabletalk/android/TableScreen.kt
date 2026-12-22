package app.tabletalk.android

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.min
import app.tabletalk.design.Tokens
import app.tabletalk.table.LinkStatsUiState
import app.tabletalk.table.TableUiState

/**
 * The table: its title, the invite QR while there is one, who is at it, one button that joins or
 * leaves, and a button for settings. [linkStats] adds the debug overlay below the roster.
 */
@Composable
fun TableScreen(
    state: TableUiState,
    settingsLabel: String,
    onJoin: () -> Unit,
    onLeave: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    linkStats: LinkStatsUiState? = null,
) {
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(
            // targetSdk 36 draws edge to edge, so keep the content clear of the status bar and cutouts.
            modifier = Modifier.safeDrawingPadding().padding(Tokens.spaceMd),
            verticalArrangement = Arrangement.spacedBy(Tokens.spaceMd),
        ) {
            Text(
                text = state.title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            state.endReason?.let { Text(text = it, style = MaterialTheme.typography.bodyLarge) }
            TableContents(state, linkStats, Modifier.weight(1f, fill = false))
            Button(onClick = if (state.isJoined) onLeave else onJoin, shape = MaterialTheme.shapes.medium) {
                Text(state.actionLabel, style = MaterialTheme.typography.bodyLarge)
            }
            TextButton(onClick = onOpenSettings, shape = MaterialTheme.shapes.medium) {
                Text(settingsLabel, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

/** What scrolls between the title and the buttons. */
@Composable
private fun TableContents(
    state: TableUiState,
    linkStats: LinkStatsUiState?,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier) {
        // Fits the height as well as the width, so the whole code is on screen to be scanned.
        val qrSide = min(maxWidth, maxHeight)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(Tokens.spaceMd)) {
            state.invite?.let { item { InviteQr(it.text, it.description, Modifier.size(qrSide)) } }
            items(state.participantNames) { name ->
                Text(text = name, style = MaterialTheme.typography.bodyLarge)
            }
            linkStats?.let { item { DebugOverlay(it) } }
        }
    }
}
