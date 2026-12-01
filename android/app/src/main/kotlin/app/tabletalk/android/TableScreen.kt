package app.tabletalk.android

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.tabletalk.design.Tokens
import app.tabletalk.table.TableUiState

/** The table: its title, who is at it, one button that joins or leaves, and a button for settings. */
@Composable
fun TableScreen(
    state: TableUiState,
    settingsLabel: String,
    onJoin: () -> Unit,
    onLeave: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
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
            LazyColumn(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(Tokens.spaceMd),
            ) {
                items(state.participantNames) { name ->
                    Text(text = name, style = MaterialTheme.typography.bodyLarge)
                }
            }
            Button(onClick = if (state.isJoined) onLeave else onJoin, shape = MaterialTheme.shapes.medium) {
                Text(state.actionLabel, style = MaterialTheme.typography.bodyLarge)
            }
            TextButton(onClick = onOpenSettings, shape = MaterialTheme.shapes.medium) {
                Text(settingsLabel, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
