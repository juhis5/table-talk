import Shared
import SwiftUI

/// The table: its title, who is at it, why it isn't joined, one button that joins or leaves, and a
/// button for settings.
struct TableScreen: View {
    let state: TableUiState
    let settingsLabel: String
    /// Why joining couldn't start; shown instead of the reason the last visit ended.
    let joinProblem: String?
    let onJoin: () -> Void
    let onLeave: () -> Void
    let onOpenSettings: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: Tokens.spaceMd) {
            Text(state.title)
                .typeBody()
                .foregroundStyle(Tokens.colorPrimary)
            // A short list sits just above the button; a long one scrolls in the space that's left.
            ViewThatFits(in: .vertical) {
                participants
                ScrollView { participants }
            }
            if let notice = joinProblem ?? state.endReason {
                Text(notice).typeBody()
            }
            Button(action: state.isJoined ? onLeave : onJoin) {
                Text(state.actionLabel).typeBody()
            }
            .buttonStyle(.borderedProminent)
            .buttonBorderShape(.roundedRectangle(radius: Tokens.radiusMd))
            Button(action: onOpenSettings) {
                Text(settingsLabel).typeBody()
            }
            .buttonBorderShape(.roundedRectangle(radius: Tokens.radiusMd))
        }
        .padding(Tokens.spaceMd)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        // The background runs edge to edge, past the safe area the content stays inside.
        .background(Tokens.colorSurface)
    }

    private var participants: some View {
        VStack(alignment: .leading, spacing: Tokens.spaceMd) {
            ForEach(Array(state.participantNames.enumerated()), id: \.offset) { _, name in
                Text(name).typeBody()
            }
        }
    }
}
