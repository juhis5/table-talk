import Shared

extension VoiceEngine {
    /// The microphone as the shared code's port.
    func makeCapture() -> any AudioCapture {
        EngineCapture(engine: self)
    }

    /// The speaker or earbuds as the shared code's port.
    func makeOutput() -> any AudioOutput {
        EngineOutput(engine: self)
    }
}

/// One frame of samples, preallocated for the trip between a ring and a Kotlin array.
private final class FrameBuffer {
    let count = Int(AudioFormat.shared.SAMPLES_PER_FRAME)
    let samples: UnsafeMutablePointer<Int16>

    init() {
        samples = .allocate(capacity: count)
        samples.initialize(repeating: 0, count: count)
    }

    deinit {
        samples.deallocate()
    }
}

private final class EngineCapture: NSObject, AudioCapture {
    private let engine: VoiceEngine
    private let frame = FrameBuffer()
    // The engine keeps filling the ring for as long as the output runs.
    private var isStarted = false

    init(engine: VoiceEngine) {
        self.engine = engine
    }

    func startAudio() throws {
        try engine.start(.capture)
        isStarted = true
    }

    func stop() {
        isStarted = false
        engine.stop(.capture)
    }

    func read(pcm: KotlinShortArray) -> Bool {
        precondition(Int(pcm.size) == frame.count)
        guard isStarted, engine.captureRing.read(into: frame.samples, count: frame.count) else { return false }
        pcm.readFrom(source: frame.samples)
        return true
    }
}

private final class EngineOutput: NSObject, AudioOutput {
    private let engine: VoiceEngine
    private let frame = FrameBuffer()

    init(engine: VoiceEngine) {
        self.engine = engine
    }

    var bufferedSamples: Int32 {
        Int32(engine.outputRing.bufferedCount)
    }

    func startAudio() throws {
        try engine.start(.output)
    }

    func stop() {
        engine.stop(.output)
    }

    func write(pcm: KotlinShortArray) -> Bool {
        precondition(Int(pcm.size) == frame.count)
        pcm.writeTo(destination: frame.samples)
        return engine.outputRing.write(frame.samples, count: frame.count)
    }
}
