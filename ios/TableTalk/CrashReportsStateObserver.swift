import Observation
import Shared

/// Republishes the crash reports view model's state for SwiftUI, which can't observe a Kotlin flow.
@MainActor
@Observable
final class CrashReportsStateObserver {
    let viewModel: CrashReportsViewModel
    private(set) var state: CrashReportsUiState

    init(viewModel: CrashReportsViewModel) {
        self.viewModel = viewModel
        state = viewModel.currentUiState
        // Runs until the view model is cleared, which for the app's one view model is when the app ends.
        _ = viewModel.watchUiState { [weak self] state in
            self?.state = state
        }
    }
}
