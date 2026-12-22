// Sendable is safe: each counter has one writer, and its release store publishes the samples the
// other side reads after its acquire load. The storage and counters never move.
/// A lock-free ring of 16-bit PCM samples between one producer thread and one consumer thread.
///
/// Nothing here allocates, locks or calls Kotlin or Objective-C after `init`, so either side may be
/// a real-time audio callback.
final class SampleRing: @unchecked Sendable {
    private let capacity: Int
    private let mask: UInt32
    private let storage: UnsafeMutablePointer<Int16>
    // Free-running: they wrap at UInt32.max, and `written &- taken` stays the number buffered.
    private let written: UnsafeMutablePointer<UInt32>
    private let taken: UnsafeMutablePointer<UInt32>

    /// Holds at most `capacity` samples. `firstCounter` lets a test start the counters near overflow.
    init(capacity: Int, firstCounter: UInt32 = 0) {
        precondition(capacity > 0)
        // A power of two, so a counter maps to its slot with a mask that survives counter overflow.
        var slots = 1
        while slots < capacity { slots *= 2 }
        self.capacity = capacity
        mask = UInt32(slots - 1)
        storage = .allocate(capacity: slots)
        storage.initialize(repeating: 0, count: slots)
        written = .allocate(capacity: 1)
        written.initialize(to: firstCounter)
        taken = .allocate(capacity: 1)
        taken.initialize(to: firstCounter)
    }

    deinit {
        storage.deallocate()
        written.deallocate()
        taken.deallocate()
    }

    /// Samples written and not yet read.
    var bufferedCount: Int {
        // `taken` first: reading it last could see it pass an older `written`.
        let read = atomicCounterLoad(taken)
        return Int(atomicCounterLoad(written) &- read)
    }

    /// Producer: stores all `count` samples, or returns false and stores none when they don't fit.
    func write(_ samples: UnsafePointer<Int16>, count: Int) -> Bool {
        guard count <= capacity - bufferedCount else { return false }
        let start = atomicCounterLoad(written)
        for index in 0..<count {
            storage[slot(start, index)] = samples[index]
        }
        atomicCounterStore(written, start &+ UInt32(count))
        return true
    }

    /// Consumer: takes `count` samples, or returns false and takes none when fewer are buffered.
    func read(into samples: UnsafeMutablePointer<Int16>, count: Int) -> Bool {
        guard count <= bufferedCount else { return false }
        let start = atomicCounterLoad(taken)
        for index in 0..<count {
            samples[index] = storage[slot(start, index)]
        }
        atomicCounterStore(taken, start &+ UInt32(count))
        return true
    }

    /// Producer: stores as many samples as fit, clipped to 16 bits, and drops the rest.
    func writeClipping(_ samples: UnsafePointer<Float>, count: Int) {
        let stored = min(count, capacity - bufferedCount)
        let start = atomicCounterLoad(written)
        for index in 0..<stored {
            storage[slot(start, index)] = Self.clipped(samples[index])
        }
        atomicCounterStore(written, start &+ UInt32(stored))
    }

    /// Consumer: fills all of `samples`, with silence where nothing is buffered.
    func readPadding(into samples: UnsafeMutablePointer<Float>, count: Int) {
        let available = min(count, bufferedCount)
        let start = atomicCounterLoad(taken)
        for index in 0..<available {
            samples[index] = Float(storage[slot(start, index)]) / 32_768
        }
        for index in available..<count {
            samples[index] = 0
        }
        atomicCounterStore(taken, start &+ UInt32(available))
    }

    /// Drops everything buffered. For the consumer, or anyone while the consumer is stopped.
    func reset() {
        atomicCounterStore(taken, atomicCounterLoad(written))
    }

    private func slot(_ start: UInt32, _ index: Int) -> Int {
        Int((start &+ UInt32(index)) & mask)
    }

    private static func clipped(_ sample: Float) -> Int16 {
        // Converting NaN to an integer traps.
        guard !sample.isNaN else { return 0 }
        return Int16(max(-32_768, min(32_767, sample * 32_768)))
    }
}
