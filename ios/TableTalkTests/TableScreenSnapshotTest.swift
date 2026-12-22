import Shared
import SnapshotTesting
import SwiftUI
import Testing

@testable import TableTalk

/// Records and verifies the approved screenshot of the table screen.
///
/// Rendering differs between iOS versions, so record on the simulator that CI's ios job uses.
@MainActor
struct TableScreenSnapshotTest {
    @Test
    func tableWithTwoParticipantsAndTheDeviceJoined() {
        let state = TableUiState(
            title: "Table",
            participantNames: ["Ben's iPhone", "Ana's Pixel"],
            isJoined: true,
            actionLabel: "Leave",
            endReason: nil,
            invite: nil
        )
        let screen = TableScreen(
            state: state,
            settingsLabel: "Settings",
            joinProblem: nil,
            onJoin: {},
            onLeave: {},
            onOpenSettings: {}
        ).tableTalkTheme()

        assertSnapshot(of: screen, as: .image(layout: .device(config: .iPhone13)))
    }

    @Test
    func tableSayingWhyJoiningCouldNotStart() {
        let state = TableUiState(
            title: "Table",
            participantNames: [],
            isJoined: false,
            actionLabel: "Join",
            endReason: "Couldn't reach the host",
            invite: nil
        )
        let screen = TableScreen(
            state: state,
            settingsLabel: "Settings",
            joinProblem: "Allow the microphone in Settings to join a table.",
            onJoin: {},
            onLeave: {},
            onOpenSettings: {}
        ).tableTalkTheme()

        assertSnapshot(of: screen, as: .image(layout: .device(config: .iPhone13)))
    }
}
