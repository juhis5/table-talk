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
        if (store.consent == CrashReportConsent.Allowed) reporter.start()
    }

    /** Remembers "allowed", closes the question and starts the reporter. */
    fun allow() = setEnabled(true)

    /** Remembers "declined", closes the question and stops the reporter, deleting queued reports. */
    fun decline() = setEnabled(false)

    /** Applies the settings switch: on starts the reporter, off stops it and deletes queued reports. */
    fun setEnabled(enabled: Boolean) {
        val answer = if (enabled) CrashReportConsent.Allowed else CrashReportConsent.Declined
        store.consent = answer
        if (enabled) reporter.start() else reporter.stop()
        state.value = answer.toUiState()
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
