import Shared
import SwiftUI

/// The debug overlay: the connection, then how each other participant's voice is arriving.
struct LinkStatsOverlay: View {
    let state: LinkStatsUiState

    var body: some View {
        VStack(alignment: .leading, spacing: Tokens.spaceMd) {
            Text(state.connectionLabel)
                .typeBody()
                .foregroundStyle(Tokens.colorPrimary)
            ForEach(Array(state.senders.enumerated()), id: \.offset) { _, sender in
                Text(verbatim: "\(sender.name): \(sender.summary)").typeBody()
            }
        }
        .padding(Tokens.spaceMd)
        .background(Tokens.colorSurface, in: RoundedRectangle(cornerRadius: Tokens.radiusMd))
    }
}
