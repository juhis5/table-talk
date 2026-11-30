package app.tabletalk.diagnostics

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

// Swift sees a Kotlin StateFlow as an untyped protocol it can't collect, so the SwiftUI app reads
// the state through these two typed members instead.

/** The state the screens show now, typed for Swift. */
val CrashReportsViewModel.currentUiState: CrashReportsUiState
    get() = uiState.value

/**
 * Calls [onEach] on the main thread with every new [CrashReportsUiState] until the returned job is
 * cancelled or the view model is cleared.
 */
fun CrashReportsViewModel.watchUiState(onEach: (CrashReportsUiState) -> Unit): Job {
    val state = uiState
    return viewModelScope.launch { state.collect(onEach) }
}
