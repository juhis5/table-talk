package app.tabletalk.table

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

// Swift sees a Kotlin StateFlow as an untyped protocol it can't collect, so the SwiftUI app reads
// the state through these two typed members instead.

/** The state the screen shows now, typed for Swift. */
val TableViewModel.currentUiState: TableUiState
    get() = uiState.value

/**
 * Calls [onEach] on the main thread with every new [TableUiState] until the returned job is
 * cancelled or the view model is cleared.
 */
fun TableViewModel.watchUiState(onEach: (TableUiState) -> Unit): Job = viewModelScope.launch { uiState.collect(onEach) }
