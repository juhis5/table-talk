import Shared
import SwiftUI

/// The settings: its title and one switch that turns crash reports on or off.
struct SettingsScreen: View {
    let state: CrashReportsUiState
    let onAllow: () -> Void
    let onDecline: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: Tokens.spaceMd) {
            Text(state.settingsTitle)
                .typeBody()
                .foregroundStyle(Tokens.colorPrimary)
            Toggle(isOn: isOn) {
                Text(state.switchLabel).typeBody()
            }
        }
        .padding(Tokens.spaceMd)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .background(Tokens.colorSurface)
    }

    private var isOn: Binding<Bool> {
        Binding(
            get: { state.isEnabled },
            set: { $0 ? onAllow() : onDecline() }
        )
    }
}
