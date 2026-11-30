import Shared
import SwiftUI

extension View {
    /// The one-time question over this view while `state` says it is open; only the two buttons
    /// answer it, so it opens and closes with the state alone.
    func firstLaunchQuestion(
        _ state: CrashReportsUiState,
        onAllow: @escaping () -> Void,
        onDecline: @escaping () -> Void
    ) -> some View {
        alert(
            state.questionTitle,
            isPresented: .constant(state.showFirstLaunchQuestion),
            actions: {
                Button(state.declineLabel, action: onDecline)
                Button(state.allowLabel, action: onAllow)
            },
            message: { Text(state.questionBody) }
        )
    }
}
