import Foundation
import Shared

/// Collects what a `DatagramLink` reports, in order.
final class LinkRecorder: NSObject, DatagramLinkListener, Sendable {
    enum Event: Equatable, Sendable {
        case connected
        case received(Data)
        case lost(String)
    }

    private let events: AsyncStream<Event>
    private let continuation: AsyncStream<Event>.Continuation

    override init() {
        (events, continuation) = AsyncStream.makeStream(of: Event.self)
    }

    func onConnected() {
        continuation.yield(.connected)
    }

    func onReceived(bytes: UnsafeMutableRawPointer, count: Int32) {
        continuation.yield(.received(Data(bytes: bytes, count: Int(count))))
    }

    func onLost(reason: String) {
        continuation.yield(.lost(reason))
    }

    /// Waits for the next report.
    func next() async -> Event? {
        await events.next()
    }

    /// Ends the recording and returns the reports nobody has read.
    func remaining() async -> [Event] {
        continuation.finish()
        var rest: [Event] = []
        for await event in events { rest.append(event) }
        return rest
    }
}

extension AsyncStream where Element: Sendable {
    /// Waits for the next element; `nil` once the stream has ended or the test's time limit is up.
    func next() async -> Element? {
        await first { _ in true }
    }
}
