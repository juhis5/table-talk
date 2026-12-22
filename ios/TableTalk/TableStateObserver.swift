import Observation
import Shared

/// Republishes the shared view model's state for SwiftUI, which can't observe a Kotlin flow.
@MainActor
@Observable
final class TableStateObserver {
    let viewModel: TableViewModel
    private(set) var state: TableUiState
    /// What the debug overlay shows; it changes only in debug builds, which have the overlay.
    private(set) var linkStats: LinkStatsUiState

    init(viewModel: TableViewModel) {
        self.viewModel = viewModel
        state = viewModel.currentUiState
        linkStats = viewModel.currentLinkStats
        // Runs until the view model is cleared, which for the app's one table is when the app ends.
        _ = viewModel.watchUiState { [weak self] state in
            self?.state = state
        }
        #if DEBUG
            _ = viewModel.watchLinkStats { [weak self] stats in
                self?.linkStats = stats
            }
        #endif
    }
}
