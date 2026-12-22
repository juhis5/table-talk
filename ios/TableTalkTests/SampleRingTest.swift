import Testing

@testable import TableTalk

struct SampleRingTest {
    private func write(_ samples: [Int16], to ring: SampleRing) -> Bool {
        var samples = samples
        let count = samples.count
        return samples.withUnsafeMutableBufferPointer { buffer in
            guard let start = buffer.baseAddress else { return false }
            return ring.write(start, count: count)
        }
    }

    private func read(_ count: Int, from ring: SampleRing) -> [Int16]? {
        var samples = [Int16](repeating: 0, count: count)
        let isRead = samples.withUnsafeMutableBufferPointer { buffer in
            guard let start = buffer.baseAddress else { return false }
            return ring.read(into: start, count: count)
        }
        return isRead ? samples : nil
    }

    @Test
    func wrappingAroundTheEndKeepsTheOrder() {
        let ring = SampleRing(capacity: 4)
        #expect(write([1, 2, 3], to: ring))
        #expect(read(3, from: ring) == [1, 2, 3])

        #expect(write([4, 5, 6], to: ring))
        #expect(read(3, from: ring) == [4, 5, 6])
    }

    @Test
    func aWriteWithoutRoomStoresNothing() {
        // 6 rounds up to 8 slots of storage; the limit stays 6.
        let ring = SampleRing(capacity: 6)
        #expect(write([1, 2, 3, 4], to: ring))

        #expect(!write([5, 6, 7], to: ring))
        #expect(ring.bufferedCount == 4)
        #expect(read(4, from: ring) == [1, 2, 3, 4])
    }

    @Test
    func aReadOfMoreThanIsBufferedTakesNothing() {
        let ring = SampleRing(capacity: 4)
        #expect(write([1, 2], to: ring))

        #expect(read(3, from: ring) == nil)
        #expect(ring.bufferedCount == 2)
    }

    @Test
    func microphoneSamplesAreClippedToSixteenBits() {
        let ring = SampleRing(capacity: 8)
        let microphone: [Float] = [0, 0.5, 2, -2, .nan]
        microphone.withUnsafeBufferPointer { buffer in
            guard let start = buffer.baseAddress else { return }
            ring.writeClipping(start, count: buffer.count)
        }

        #expect(read(5, from: ring) == [0, 16_384, 32_767, -32_768, 0])
    }

    @Test
    func microphoneSamplesThatDoNotFitAreDropped() {
        let ring = SampleRing(capacity: 2)
        let microphone: [Float] = [0.5, -0.5, 0.25]
        microphone.withUnsafeBufferPointer { buffer in
            guard let start = buffer.baseAddress else { return }
            ring.writeClipping(start, count: buffer.count)
        }

        #expect(ring.bufferedCount == 2)
        #expect(read(2, from: ring) == [16_384, -16_384])
    }

    @Test
    func theSpeakerGetsSilenceForMissingSamples() {
        let ring = SampleRing(capacity: 4)
        #expect(write([16_384, -32_768], to: ring))

        var speaker = [Float](repeating: 1, count: 4)
        speaker.withUnsafeMutableBufferPointer { buffer in
            guard let start = buffer.baseAddress else { return }
            ring.readPadding(into: start, count: buffer.count)
        }

        #expect(speaker == [0.5, -1, 0, 0])
        #expect(ring.bufferedCount == 0)
    }

    @Test
    func resetDropsWhatIsBuffered() {
        let ring = SampleRing(capacity: 4)
        #expect(write([1, 2], to: ring))

        ring.reset()

        #expect(ring.bufferedCount == 0)
        #expect(write([3, 4, 5, 6], to: ring))
        #expect(read(4, from: ring) == [3, 4, 5, 6])
    }

    @Test
    func theCountersSurviveOverflow() {
        let ring = SampleRing(capacity: 4, firstCounter: UInt32.max - 1)
        #expect(write([1, 2, 3, 4], to: ring))

        #expect(ring.bufferedCount == 4)
        #expect(read(4, from: ring) == [1, 2, 3, 4])
    }
}
