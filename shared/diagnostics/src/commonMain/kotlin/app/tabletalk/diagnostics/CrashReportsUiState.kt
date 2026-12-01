package app.tabletalk.diagnostics

/** What the first-launch question and the settings screen show; both apps render it, strings included. */
data class CrashReportsUiState(
    /** True while the user has not answered; the app shows the question over the table screen. */
    val showFirstLaunchQuestion: Boolean,
    val questionTitle: String,
    val questionBody: String,
    val allowLabel: String,
    val declineLabel: String,
    /** Label of the button on the table screen that opens the settings screen. */
    val settingsButtonLabel: String,
    val settingsTitle: String,
    val switchLabel: String,
    /** Whether the switch is on: the user allowed crash reports. */
    val isEnabled: Boolean,
)
