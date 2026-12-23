import Shared
import SnapshotTesting
import SwiftUI
import Testing

@testable import TableTalk

/// Records and verifies the approved screenshot of the scan screen.
///
/// Rendering differs between iOS versions, so record on the simulator that CI's ios job uses.
@MainActor
struct ScanScreenSnapshotTest {
    @Test
    func scannerAfterACodeThatIsNotAnInvite() {
        let state = ScanUiState(
            isScannerOpen: true,
            title: "Join a table",
            hint: "Point the camera at the code on the host's phone.",
            cancelLabel: "Cancel",
            problem: "That isn't a Table-talk code."
        )
        // A plain placeholder: a test has no camera.
        let screen = ScanScreen(state: state, onCancel: {}, camera: { Color.gray })
            .tableTalkTheme()

        assertSnapshot(of: screen, as: .image(layout: .device(config: .iPhone13)))
    }
}
