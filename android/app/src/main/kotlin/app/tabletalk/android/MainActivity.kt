package app.tabletalk.android

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.tabletalk.diagnostics.CrashReportsViewModel
import app.tabletalk.table.TableViewModel
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val viewModel = viewModel { TableViewModel(AndroidDeviceName(applicationContext.contentResolver)) }
            val crashReports = viewModel { crashReportsViewModel() }
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val crashState by crashReports.uiState.collectAsStateWithLifecycle()
            var isSettingsOpen by rememberSaveable { mutableStateOf(false) }
            TableTalkTheme {
                if (isSettingsOpen) {
                    BackHandler { isSettingsOpen = false }
                    SettingsScreen(crashState, onAllow = crashReports::allow, onDecline = crashReports::decline)
                } else {
                    TableScreen(
                        state,
                        settingsLabel = crashState.settingsButtonLabel,
                        onJoin = viewModel::join,
                        onLeave = viewModel::leave,
                        onOpenSettings = { isSettingsOpen = true },
                    )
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
