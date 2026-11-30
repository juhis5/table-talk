package app.tabletalk.diagnostics

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Asks once whether to send crash reports, applies the answer to the [CrashReporter] and exposes
 * the result as [uiState].
 *
 * The reporter is started only for a saved or just-given "allowed"; before that nothing runs.
 */
class CrashReportsViewModel(
    private val store: ConsentStore,
    private val reporter: CrashReporter,
) : ViewModel() {
    private val state = MutableStateFlow(store.consent.toUiState())

    val uiState: StateFlow<CrashReportsUiState> = state.asStateFlow()

    init {
        // A saved "declined" stops the reporter again, finishing an opt-out that was interrupted.
        when (store.consent) {
            CrashReportConsent.Allowed -> reporter.start()
            CrashReportConsent.Declined -> reporter.stop()
            CrashReportConsent.NotAsked -> Unit
        }
    }

    /**
     * Remembers "allowed", closes the question and starts the reporter. It stops the reporter
     * first, so anything an interrupted or failed opt-out left on the phone is deleted and the
     * consent time starts again.
     */
    fun allow() {
        reporter.stop()
        store.consent = CrashReportConsent.Allowed
        reporter.start()
        state.value = CrashReportConsent.Allowed.toUiState()
    }

    /** Remembers "declined", closes the question and stops the reporter, deleting queued reports. */
    fun decline() {
        store.consent = CrashReportConsent.Declined
        reporter.stop()
        state.value = CrashReportConsent.Declined.toUiState()
    }

    private fun CrashReportConsent.toUiState() =
        CrashReportsUiState(
            showFirstLaunchQuestion = this == CrashReportConsent.NotAsked,
            questionTitle = "Send crash reports?",
            questionBody =
                "Reports never contain audio or personal data, " +
                    "and are sent later when the phone is online.",
            allowLabel = "Allow",
            declineLabel = "Don't allow",
            settingsButtonLabel = "Settings",
            settingsTitle = "Settings",
            switchLabel = "Send crash reports",
            isEnabled = this == CrashReportConsent.Allowed,
        )
}
