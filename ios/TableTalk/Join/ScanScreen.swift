import Shared
import SwiftUI

/// The scanner: what to point the camera at, the camera's picture and a button to give up.
struct ScanScreen<Camera: View>: View {
    let state: ScanUiState
    let onCancel: () -> Void
    @ViewBuilder let camera: Camera

    var body: some View {
        VStack(alignment: .leading, spacing: Tokens.spaceMd) {
            Text(state.title)
                .typeBody()
                .foregroundStyle(Tokens.colorPrimary)
            Text(state.hint).typeBody()
            camera
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .clipShape(RoundedRectangle(cornerRadius: Tokens.radiusMd))
            if let problem = state.problem {
                Text(problem).typeBody()
            }
            Button(action: onCancel) {
                Text(state.cancelLabel).typeBody()
            }
            .buttonBorderShape(.roundedRectangle(radius: Tokens.radiusMd))
        }
        .padding(Tokens.spaceMd)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .background(Tokens.colorSurface)
    }
}
