package app.tabletalk.android

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.tabletalk.diagnostics.CrashReportsViewModel
import app.tabletalk.table.TableRole
import app.tabletalk.table.TableViewModel
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Made here, so the view model's factory doesn't hold on to this activity after a rotation.
        val hostedTable = HostedTable(this)
        setContent {
            val viewModel = viewModel { TableViewModel(TableRole.HOST) { hostedTable.newSession() } }
            val crashReports = viewModel { crashReportsViewModel() }
            val crashState by crashReports.uiState.collectAsStateWithLifecycle()
            var isSettingsOpen by rememberSaveable { mutableStateOf(false) }
            TableTalkTheme {
                if (isSettingsOpen) {
                    BackHandler { isSettingsOpen = false }
                    SettingsScreen(crashState, onAllow = crashReports::allow, onDecline = crashReports::decline)
                } else {
                    Table(viewModel, crashState.settingsButtonLabel, onOpenSettings = { isSettingsOpen = true })
                    if (crashState.showFirstLaunchQuestion) {
                        FirstLaunchQuestion(
                            crashState,
                            onAllow = crashReports::allow,
                            onDecline = crashReports::decline,
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun Table(
        viewModel: TableViewModel,
        settingsLabel: String,
        onOpenSettings: () -> Unit,
    ) {
        val state by viewModel.uiState.collectAsStateWithLifecycle()
        val linkStats by viewModel.linkStats.collectAsStateWithLifecycle()
        TableScreen(
            state,
            settingsLabel,
            onJoin = hostAction(viewModel::join),
            onLeave = viewModel::leave,
            onOpenSettings = onOpenSettings,
            linkStats = linkStats.takeIf { BuildConfig.DEBUG && state.isJoined },
        )
    }

    private fun crashReportsViewModel() =
        CrashReportsViewModel(
            SharedPreferencesConsentStore(getSharedPreferences("diagnostics", Context.MODE_PRIVATE)),
            SentryCrashReporter(
                applicationContext,
                File(cacheDir, "sentry"),
                BuildConfig.SENTRY_DSN,
                System::currentTimeMillis,
            ),
        )
}
