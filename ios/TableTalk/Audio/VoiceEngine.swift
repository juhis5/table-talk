import AVFAudio
import Foundation
import OSLog
import Shared

// Starting values, not yet measured on devices. The output limit bounds the latency the ring can add
// (40 ms at 48 kHz); the capture limit (about 170 ms) rides out a late processing thread.
private let outputRingSamples = 1_920
private let captureRingSamples = 8_192
private let ioBufferSeconds = 0.005

private let logger = Logger(subsystem: "app.tabletalk", category: "audio")

/// Why the microphone or speaker couldn't start, beyond what AVFAudio reports itself.
///
/// The session shows the description to the user as the reason it ended.
enum VoiceEngineError: LocalizedError {
    case microphoneNotAllowed
    case noMicrophone
    case unsupportedFormat

    var errorDescription: String? {
        switch self {
        case .microphoneNotAllowed: "Table-talk isn't allowed to use the microphone"
        case .noMicrophone: "No microphone is available"
        case .unsupportedFormat: "The audio format isn't supported"
        }
    }
}

// Sendable is safe: the mutable state is only touched on `queue`, and the rings are Sendable.
/// The microphone and speaker behind one `AVAudioEngine` with voice processing (echo cancellation
/// and noise suppression).
///
/// The real-time blocks only move samples to and from the rings (ADR 0014). The engine runs while
/// either side is started. Thread-safe, but each adapter's calls must stay on one thread at a time,
/// because a ring has one producer and one consumer.
final class VoiceEngine: @unchecked Sendable {
    enum Side {
        case capture, output
    }

    let captureRing: SampleRing
    let outputRing: SampleRing

    private let queue = DispatchQueue(label: "app.tabletalk.audio.engine")
    private let engine = AVAudioEngine()
    private let microphone: AVAudioSinkNode
    private let speaker: AVAudioSourceNode
    private var started: Set<Side> = []
    private var configurationObserver: (any NSObjectProtocol)?

    init() {
        let captureRing = SampleRing(capacity: captureRingSamples)
        let outputRing = SampleRing(capacity: outputRingSamples)
        self.captureRing = captureRing
        self.outputRing = outputRing
        microphone = Self.sinkNode(into: captureRing)
        speaker = Self.sourceNode(from: outputRing)
        engine.attach(microphone)
        engine.attach(speaker)
        // The engine stops itself when the route changes, for example when AirPods connect.
        configurationObserver = NotificationCenter.default.addObserver(
            forName: .AVAudioEngineConfigurationChange, object: engine, queue: nil
        ) { [weak self] _ in
            self?.restartAfterConfigurationChange()
        }
    }

    deinit {
        if let configurationObserver {
            NotificationCenter.default.removeObserver(configurationObserver)
        }
    }

    /// Starts `side`, and the engine if it isn't running.
    ///
    /// - Throws: When the audio session or the engine can't start.
    func start(_ side: Side) throws {
        try queue.sync {
            if started.contains(side), engine.isRunning { return }
            // The microphone may have kept filling the ring for the speaker's sake.
            if side == .capture { captureRing.reset() }
            started.insert(side)
            if engine.isRunning {
                silenceStoppedSides()
                return
            }
            do {
                try startEngine()
            } catch {
                started.remove(side)
                if started.isEmpty { deactivateSession() }
                throw error
            }
        }
    }

    /// Stops `side`. Stopping the last one also stops the engine and releases the audio session.
    ///
    /// While the other side runs, the engine does too, with this side silent.
    func stop(_ side: Side) {
        queue.sync {
            guard started.remove(side) != nil else { return }
            guard started.isEmpty else {
                silenceStoppedSides()
                return
            }
            engine.stop()
            captureRing.reset()
            outputRing.reset()
            deactivateSession()
        }
    }

    // Restarting the engine without the stopped side would interrupt the other one.
    private func silenceStoppedSides() {
        engine.inputNode.isVoiceProcessingInputMuted = !started.contains(.capture)
        speaker.volume = started.contains(.output) ? 1 : 0
    }

    private func restartAfterConfigurationChange() {
        queue.async { [self] in
            guard !started.isEmpty, !engine.isRunning else { return }
            do {
                try startEngine()
            } catch {
                // No caller to throw to; the next route change or start tries again.
                logger.error("The audio engine didn't restart: \(error.localizedDescription, privacy: .public)")
            }
        }
    }

    private func startEngine() throws {
        // Without permission iOS records silence instead of failing.
        guard AVAudioApplication.shared.recordPermission == .granted else {
            throw VoiceEngineError.microphoneNotAllowed
        }
        let sampleRate = Double(AudioFormat.shared.SAMPLE_RATE_HZ)
        try activateSession(sampleRate: sampleRate)

        let input = engine.inputNode
        // Connecting an input with no sample rate raises an Objective-C exception Swift can't catch.
        guard input.inputFormat(forBus: 0).sampleRate > 0 else { throw VoiceEngineError.noMicrophone }
        // Only allowed while the engine is stopped; it turns on for the output node too.
        if !input.isVoiceProcessingEnabled {
            try input.setVoiceProcessingEnabled(true)
        }
        guard let format = AVAudioFormat(standardFormatWithSampleRate: sampleRate, channels: 1) else {
            throw VoiceEngineError.unsupportedFormat
        }
        engine.disconnectNodeOutput(input)
        engine.disconnectNodeOutput(speaker)
        // A sink node can't convert sample rates, but with voice processing the input node's client
        // format may differ from the hardware's, so the input node delivers 48 kHz itself.
        engine.connect(input, to: microphone, format: format)
        engine.connect(speaker, to: engine.mainMixerNode, format: format)
        // Voice processing needs the same format on both sides; left alone, the engine would use the
        // hardware's here.
        engine.connect(engine.mainMixerNode, to: engine.outputNode, format: format)
        silenceStoppedSides()
        engine.prepare()
        try engine.start()
    }

    private func activateSession(sampleRate: Double) throws {
        let session = AVAudioSession.sharedInstance()
        try session.setCategory(.playAndRecord, mode: .voiceChat, options: [.allowBluetoothHFP])
        try session.setPreferredSampleRate(sampleRate)
        try session.setPreferredIOBufferDuration(ioBufferSeconds)
        try session.setActive(true)
    }

    private func deactivateSession() {
        do {
            try AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
        } catch {
            logger.error("The audio session didn't deactivate: \(error.localizedDescription, privacy: .public)")
        }
    }

    // Static, so the real-time blocks can capture nothing but their ring.
    private static func sinkNode(into ring: SampleRing) -> AVAudioSinkNode {
        AVAudioSinkNode { _, frameCount, inputData in
            let buffers = UnsafeMutableAudioBufferListPointer(UnsafeMutablePointer(mutating: inputData))
            if let samples = buffers.first?.mData {
                ring.writeClipping(samples.assumingMemoryBound(to: Float.self), count: Int(frameCount))
            }
            return noErr
        }
    }

    private static func sourceNode(from ring: SampleRing) -> AVAudioSourceNode {
        AVAudioSourceNode { _, _, frameCount, outputData in
            if let samples = UnsafeMutableAudioBufferListPointer(outputData).first?.mData {
                ring.readPadding(into: samples.assumingMemoryBound(to: Float.self), count: Int(frameCount))
            }
            return noErr
        }
    }
}
