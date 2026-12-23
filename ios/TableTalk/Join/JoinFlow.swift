import AVFAudio
import AVFoundation
import Observation
import Shared

/// The invite scanned last; the next session joins its table.
@MainActor
private final class ScannedInvite {
    var value: InviteHotspot?
}

/// Joining a hotspot table: asks for the permissions, scans the host's code and joins with it.
@MainActor
@Observable
final class JoinFlow {
    let table: TableStateObserver
    let scanner = ScanViewModel()
    private(set) var scan: ScanUiState
    private let invite: ScannedInvite

    /// Why joining couldn't start, for the table screen; the scanner shows its own problems.
    var problem: String? {
        scan.isScannerOpen ? nil : scan.problem
    }

    init() {
        let invite = ScannedInvite()
        // One engine for the app; each session takes its own capture and output over it.
        let engine = VoiceEngine()
        // One link too, so a Wi-Fi join left over from the last visit can't undo the next one's.
        let link = HotspotLink()
        self.invite = invite
        table = TableStateObserver(
            viewModel: TableViewModel(newSession: {
                // Only `scanned` joins, and it stores the invite first.
                guard let hotspot = invite.value else { preconditionFailure("Joining needs a scanned invite") }
                return HotspotGuestSessionKt.hotspotGuestSession(
                    name: IOSDeviceName().current(),
                    invite: hotspot,
                    link: link,
                    capture: engine.makeCapture(),
                    output: engine.makeOutput()
                )
            })
        )
        scan = scanner.currentUiState
        // Runs as long as the app, like the flow itself.
        _ = scanner.watchUiState { [weak self] state in
            self?.scan = state
        }
    }

    /// Asks for the microphone, then the camera, and opens the scanner when both are allowed.
    func start() async {
        // Asked here because the audio engine refuses to start without it.
        guard await AVAudioApplication.requestRecordPermission() else {
            scanner.microphoneRefused()
            return
        }
        guard await AVCaptureDevice.requestAccess(for: .video) else {
            scanner.cameraRefused()
            return
        }
        scanner.openScanner()
    }

    /// Joins the table when `text`, from a QR code, is an invite this app can use.
    func scanned(_ text: String) {
        guard let hotspot = scanner.scanned(text: text) else { return }
        invite.value = hotspot
        table.viewModel.join()
    }

    /// Closes the scanner and says that the camera can't be used.
    func cameraFailed() {
        scanner.cameraFailed()
    }
}
