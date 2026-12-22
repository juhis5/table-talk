import Shared
import SnapshotTesting
import SwiftUI
import Testing

@testable import TableTalk

/// Records and verifies the approved screenshot of the debug overlay.
///
/// Rendering differs between iOS versions, so record on the simulator that CI's ios job uses.
@MainActor
struct LinkStatsOverlaySnapshotTest {
    @Test
    func overlayWithTwoSenders() {
        let ben = SenderLinkUiState(name: "Ben's iPhone", lossPercent: 2, jitterBufferMs: 40, latencyMs: 85)
        let ana = SenderLinkUiState(name: "Ana's Pixel", lossPercent: 0, jitterBufferMs: 30, latencyMs: 60)
        let state = LinkStatsUiState(connectionLabel: "Connected", senders: [ben, ana])
        let overlay = LinkStatsOverlay(state: state).tableTalkTheme()

        assertSnapshot(of: overlay, as: .image(layout: .device(config: .iPhone13)))
    }
}
