package app.tabletalk.android

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.tabletalk.diagnostics.CrashReportsUiState

/** The one-time question over the table screen; only the two buttons answer it. */
@Composable
fun FirstLaunchQuestion(
    state: CrashReportsUiState,
    onAllow: () -> Unit,
    onDecline: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AlertDialog(
        modifier = modifier,
        onDismissRequest = {},
        title = { Text(state.questionTitle) },
        text = { Text(state.questionBody) },
        confirmButton = { TextButton(onClick = onAllow) { Text(state.allowLabel) } },
        dismissButton = { TextButton(onClick = onDecline) { Text(state.declineLabel) } },
    )
}
