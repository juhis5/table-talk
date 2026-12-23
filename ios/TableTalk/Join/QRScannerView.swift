import AVFoundation
import OSLog
import SwiftUI

private let logger = Logger(subsystem: "app.tabletalk", category: "scanner")

/// The rear camera's picture, reporting the text of each QR code in view.
///
/// The camera runs while the view is on screen. Ask for camera access before showing it.
struct QRScannerView: UIViewRepresentable {
    let onScan: @MainActor (String) -> Void
    /// Called when the camera can't be used, so no picture will come.
    let onFailure: @MainActor () -> Void

    func makeCoordinator() -> QRCapture {
        QRCapture(onScan: onScan, onFailure: onFailure)
    }

    func makeUIView(context: Context) -> CameraPreview {
        let view = CameraPreview()
        context.coordinator.start(showingIn: view)
        return view
    }

    func updateUIView(_ uiView: CameraPreview, context: Context) {}

    static func dismantleUIView(_ uiView: CameraPreview, coordinator: QRCapture) {
        coordinator.stop()
    }
}

/// A view whose layer is the camera's picture, so it follows the view's size.
final class CameraPreview: UIView {
    override static var layerClass: AnyClass {
        AVCaptureVideoPreviewLayer.self
    }

    var previewLayer: AVCaptureVideoPreviewLayer? {
        layer as? AVCaptureVideoPreviewLayer
    }
}

// Sendable is safe: after `init`, `session` is configured, started and stopped only on `queue`
// (the preview layer is handed it before the first of those), and the callbacks never change.
/// The capture session behind one `QRScannerView`.
final class QRCapture: NSObject, AVCaptureMetadataOutputObjectsDelegate, @unchecked Sendable {
    private let onScan: @MainActor (String) -> Void
    private let onFailure: @MainActor () -> Void
    private let session = AVCaptureSession()
    // Starting and stopping block, so they stay off the main thread.
    private let queue = DispatchQueue(label: "app.tabletalk.scanner")

    init(onScan: @escaping @MainActor (String) -> Void, onFailure: @escaping @MainActor () -> Void) {
        self.onScan = onScan
        self.onFailure = onFailure
    }

    @MainActor
    func start(showingIn view: CameraPreview) {
        view.previewLayer?.videoGravity = .resizeAspectFill
        view.previewLayer?.session = session
        queue.async { [self] in
            if configure() { session.startRunning() }
            guard session.isRunning else {
                logger.error("The camera can't be used for scanning")
                Task { @MainActor in onFailure() }
                return
            }
        }
    }

    func stop() {
        queue.async { [self] in
            session.stopRunning()
        }
    }

    func metadataOutput(
        _ output: AVCaptureMetadataOutput,
        didOutput metadataObjects: [AVMetadataObject],
        from connection: AVCaptureConnection
    ) {
        let texts = metadataObjects.compactMap { ($0 as? AVMetadataMachineReadableCodeObject)?.stringValue }
        // The delegate is set to run on the main queue.
        MainActor.assumeIsolated { texts.forEach(onScan) }
    }

    /// Returns whether the camera can scan QR codes.
    private func configure() -> Bool {
        session.beginConfiguration()
        defer { session.commitConfiguration() }
        let output = AVCaptureMetadataOutput()
        guard
            let camera = AVCaptureDevice.default(for: .video),
            let input = try? AVCaptureDeviceInput(device: camera),
            session.canAddInput(input),
            session.canAddOutput(output)
        else { return false }
        session.addInput(input)
        session.addOutput(output)
        output.setMetadataObjectsDelegate(self, queue: .main)
        // Only after adding the output: asking for a type it doesn't offer raises an exception.
        guard output.availableMetadataObjectTypes.contains(.qr) else { return false }
        output.metadataObjectTypes = [.qr]
        return true
    }
}
