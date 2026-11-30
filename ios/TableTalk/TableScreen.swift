import Shared
import SwiftUI

/// The table: its title, who is at it, and one button that joins or leaves.
struct TableScreen: View {
    let state: TableUiState
    let onJoin: () -> Void
    let onLeave: () -> Void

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
            Button(action: state.isJoined ? onLeave : onJoin) {
                Text(state.actionLabel).typeBody()
            }
            .buttonStyle(.borderedProminent)
            .buttonBorderShape(.roundedRectangle(radius: Tokens.radiusMd))
            .tint(Tokens.colorPrimary)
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
