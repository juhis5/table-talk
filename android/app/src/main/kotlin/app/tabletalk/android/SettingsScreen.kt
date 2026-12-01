package app.tabletalk.android

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import app.tabletalk.design.Tokens
import app.tabletalk.diagnostics.CrashReportsUiState

/** The settings: its title and one switch that turns crash reports on or off. */
@Composable
fun SettingsScreen(
    state: CrashReportsUiState,
    onAllow: () -> Unit,
    onDecline: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier.safeDrawingPadding().padding(Tokens.spaceMd),
            verticalArrangement = Arrangement.spacedBy(Tokens.spaceMd),
        ) {
            Text(
                text = state.settingsTitle,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = state.isEnabled,
                            role = Role.Switch,
                            onValueChange = { isOn -> if (isOn) onAllow() else onDecline() },
                        ),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(state.switchLabel, style = MaterialTheme.typography.bodyLarge)
                Switch(checked = state.isEnabled, onCheckedChange = null)
            }
        }
    }
}
