package app.tabletalk.table

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** The scanner's state now, typed for Swift. */
val ScanViewModel.currentUiState: ScanUiState
    get() = uiState.value

/**
 * Calls [onEach] on the main thread with every new [ScanUiState] until the returned job is
 * cancelled or the view model is cleared.
 */
fun ScanViewModel.watchUiState(onEach: (ScanUiState) -> Unit): Job = viewModelScope.launch { uiState.collect(onEach) }
