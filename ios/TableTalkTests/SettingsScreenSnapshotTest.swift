import Shared
import SnapshotTesting
import SwiftUI
import Testing

@testable import TableTalk

/// Records and verifies the approved screenshot of the settings screen.
///
/// The first-launch question is a system alert, which a snapshot of a view doesn't capture.
@MainActor
struct SettingsScreenSnapshotTest {
    @Test
    func settingsWithCrashReportsOn() {
        let state = CrashReportsUiState(
            showFirstLaunchQuestion: false,
            questionTitle: "Send crash reports?",
            questionBody: "Reports never contain audio or personal data.",
            allowLabel: "Allow",
            declineLabel: "Don't allow",
            settingsButtonLabel: "Settings",
            settingsTitle: "Settings",
            switchLabel: "Send crash reports",
            isEnabled: true
        )
        let screen = SettingsScreen(state: state, onAllow: {}, onDecline: {}).tableTalkTheme()

        assertSnapshot(of: screen, as: .image(layout: .device(config: .iPhone13)))
    }
}
