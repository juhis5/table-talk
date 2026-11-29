package app.tabletalk.android

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.tabletalk.design.Tokens
import app.tabletalk.table.TableUiState

/** The table: its title, who is at it, and a button to join or leave. */
@Composable
fun TableScreen(
    state: TableUiState,
    onJoin: () -> Unit,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier.padding(Tokens.spaceMd),
            verticalArrangement = Arrangement.spacedBy(Tokens.spaceMd),
        ) {
            Text(
                text = state.title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            LazyColumn(verticalArrangement = Arrangement.spacedBy(Tokens.spaceMd)) {
                items(state.participantNames) { name ->
                    Text(text = name, style = MaterialTheme.typography.bodyLarge)
                }
            }
            if (state.isJoined) {
                Button(onClick = onLeave, shape = MaterialTheme.shapes.medium) { Text(stringResource(R.string.leave)) }
            } else {
                Button(onClick = onJoin, shape = MaterialTheme.shapes.medium) { Text(stringResource(R.string.join)) }
            }
        }
    }
}
