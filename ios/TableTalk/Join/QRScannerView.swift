import AVFoundation
import OSLog
import SwiftUI

private let logger = Logger(subsystem: "app.tabletalk", category: "scanner")

/// The rear camera's picture, reporting the text of each QR code in view.
///
/// The camera runs while the view is on screen. Ask for camera access before showing it.
struct QRScannerView: UIViewRepresentable {
    let onScan: @MainActor (String) -> Void

    func makeCoordinator() -> QRCapture {
        QRCapture(onScan: onScan)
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
// (the preview layer is handed it before the first of those), and `onScan` never changes.
/// The capture session behind one `QRScannerView`.
final class QRCapture: NSObject, AVCaptureMetadataOutputObjectsDelegate, @unchecked Sendable {
    private let onScan: @MainActor (String) -> Void
    private let session = AVCaptureSession()
    // Starting and stopping block, so they stay off the main thread.
    private let queue = DispatchQueue(label: "app.tabletalk.scanner")

    init(onScan: @escaping @MainActor (String) -> Void) {
        self.onScan = onScan
    }

    @MainActor
    func start(showingIn view: CameraPreview) {
        view.previewLayer?.videoGravity = .resizeAspectFill
        view.previewLayer?.session = session
        queue.async { [self] in
            configure()
            session.startRunning()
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

    private func configure() {
        session.beginConfiguration()
        defer { session.commitConfiguration() }
        let output = AVCaptureMetadataOutput()
        guard
            let camera = AVCaptureDevice.default(for: .video),
            let input = try? AVCaptureDeviceInput(device: camera),
            session.canAddInput(input),
            session.canAddOutput(output)
        else {
            logger.error("The camera can't be used for scanning")
            return
        }
        session.addInput(input)
        session.addOutput(output)
        output.setMetadataObjectsDelegate(self, queue: .main)
        // Only after adding the output: asking for a type it doesn't offer raises an exception.
        if output.availableMetadataObjectTypes.contains(.qr) {
            output.metadataObjectTypes = [.qr]
        }
    }
}
