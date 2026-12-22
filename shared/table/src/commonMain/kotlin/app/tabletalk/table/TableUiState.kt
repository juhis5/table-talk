package app.tabletalk.table

/** What the table screen shows; both apps render the same state, strings included. */
data class TableUiState(
    val title: String,
    val participantNames: List<String>,
    val isJoined: Boolean,
    /** Label of the one button: join when [isJoined] is false, leave when it is true. */
    val actionLabel: String,
    /** Why the last visit to a table ended, unless this phone left on purpose. */
    val endReason: String? = null,
)
