package app.tabletalk.table

/** What the table screen shows; both apps render the same state. */
data class TableUiState(
    val title: String,
    val participantNames: List<String>,
    val isJoined: Boolean,
)
