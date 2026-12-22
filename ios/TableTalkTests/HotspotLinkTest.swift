import Foundation
import NetworkExtension
import OSLog
import Shared
import Testing

@testable import TableTalk

/// Records what `HotspotLink` asks of the socket under it.
private final class SocketSpy: NSObject, DatagramLink, Sendable {
    let connects: AsyncStream<String>
    private let continuation: AsyncStream<String>.Continuation

    override init() {
        (connects, continuation) = AsyncStream.makeStream(of: String.self)
    }

    func connect(invite: InviteHotspot, listener: any DatagramLinkListener) {
        continuation.yield(invite.hostAddress)
    }

    func send(bytes: UnsafeMutableRawPointer, count: Int32) {}

    func close() {}

    /// Ends the recording and returns the connects nobody has read.
    func remaining() async -> [String] {
        continuation.finish()
        var rest: [String] = []
        for await address in connects { rest.append(address) }
        return rest
    }
}

/// A hotspot system that answers when the test says so. The phone is on the host's network from
/// check number `onNetworkAtCheck` on; `currentSsid` names the Wi-Fi it's on.
private struct FakeHotspot: Sendable {
    let joins: AsyncStream<HotspotSystem.Completion>
    let removals: AsyncStream<String>
    let checks = OSAllocatedUnfairLock(initialState: 0)
    let system: HotspotSystem

    init(
        onNetworkAtCheck firstReached: Int = 1,
        currentSsid: @escaping @Sendable (@escaping @Sendable (String?) -> Void) -> Void = { $0("table") }
    ) {
        let counter = checks
        let (joins, joined) = AsyncStream.makeStream(of: HotspotSystem.Completion.self)
        let (removals, removed) = AsyncStream.makeStream(of: String.self)
        self.joins = joins
        self.removals = removals
        system = HotspotSystem(
            join: { _, _, completion in joined.yield(completion) },
            remove: { removed.yield($0) },
            reaches: { _ in
                counter.withLock { count in
                    count += 1
                    return count >= firstReached
                }
            },
            currentSsid: currentSsid
        )
    }

    func pendingJoin() async throws -> HotspotSystem.Completion {
        try #require(await joins.next())
    }
}

private func invite() -> InviteHotspot {
    InviteHotspot(ssid: "table", password: "secret", hostAddress: "192.168.49.1", port: 4000)
}

@Suite(.timeLimit(.minutes(1)))
struct HotspotLinkTest {
    @Test
    func theSocketConnectsOnceTheWifiIsJoined() async throws {
        let socket = SocketSpy()
        let hotspot = FakeHotspot()
        let link = HotspotLink(link: socket, hotspot: hotspot.system)

        link.connect(invite: invite(), listener: LinkRecorder())
        try await hotspot.pendingJoin()(nil)

        #expect(await socket.connects.next() == "192.168.49.1")
    }

    @Test
    func theSocketWaitsUntilThePhoneIsOnTheNetwork() async throws {
        let socket = SocketSpy()
        let hotspot = FakeHotspot(onNetworkAtCheck: 3)
        let link = HotspotLink(link: socket, hotspot: hotspot.system)

        link.connect(invite: invite(), listener: LinkRecorder())
        try await hotspot.pendingJoin()(nil)

        #expect(await socket.connects.next() == "192.168.49.1")
        #expect(hotspot.checks.withLock { $0 } == 3)
        #expect(await socket.remaining() == [])
    }

    @Test
    func aPhoneThatStaysOnAnotherWifiLosesTheLinkWithoutASocket() async throws {
        let socket = SocketSpy()
        let hotspot = FakeHotspot(onNetworkAtCheck: .max)
        let link = HotspotLink(link: socket, hotspot: hotspot.system, joinedLimit: .milliseconds(300))
        let recorder = LinkRecorder()

        link.connect(invite: invite(), listener: recorder)
        try await hotspot.pendingJoin()(nil)

        #expect(await recorder.next() == .lost("The phone never got onto the table's Wi-Fi"))
        #expect(await socket.remaining() == [])
    }

    @Test
    func anotherWifiInTheSameSubnetLosesTheLinkWithoutASocket() async throws {
        let socket = SocketSpy()
        let hotspot = FakeHotspot(currentSsid: { $0("home") })
        let link = HotspotLink(link: socket, hotspot: hotspot.system, joinedLimit: .milliseconds(300))
        let recorder = LinkRecorder()

        link.connect(invite: invite(), listener: recorder)
        try await hotspot.pendingJoin()(nil)

        #expect(await recorder.next() == .lost("The phone never got onto the table's Wi-Fi"))
        #expect(await socket.remaining() == [])
    }

    @Test
    func theSocketWaitsUntilThePhoneLeavesAnotherWifi() async throws {
        let socket = SocketSpy()
        let asked = OSAllocatedUnfairLock(initialState: 0)
        let hotspot = FakeHotspot(currentSsid: { answer in
            let count = asked.withLock { asked in
                asked += 1
                return asked
            }
            answer(count < 3 ? "home" : "table")
        })
        let link = HotspotLink(link: socket, hotspot: hotspot.system)

        link.connect(invite: invite(), listener: LinkRecorder())
        try await hotspot.pendingJoin()(nil)

        #expect(await socket.connects.next() == "192.168.49.1")
        #expect(asked.withLock { $0 } == 3)
        #expect(await socket.remaining() == [])
    }

    @Test
    func aPhoneThatSwitchesWifiBeforeItHasAnAddressWaitsForTheTablesWifi() async throws {
        let socket = SocketSpy()
        let asked = OSAllocatedUnfairLock(initialState: 0)
        let hotspot = FakeHotspot(
            onNetworkAtCheck: 2,
            currentSsid: { answer in
                let count = asked.withLock { asked in
                    asked += 1
                    return asked
                }
                answer(count == 2 ? "home" : "table")
            }
        )
        let link = HotspotLink(link: socket, hotspot: hotspot.system)

        link.connect(invite: invite(), listener: LinkRecorder())
        try await hotspot.pendingJoin()(nil)

        #expect(await socket.connects.next() == "192.168.49.1")
        #expect(asked.withLock { $0 } == 3)
        #expect(await socket.remaining() == [])
    }

    @Test
    func aNameCheckThatNeverAnswersStillLosesTheLink() async throws {
        let socket = SocketSpy()
        let hotspot = FakeHotspot(currentSsid: { _ in })
        let link = HotspotLink(link: socket, hotspot: hotspot.system, joinedLimit: .milliseconds(300))
        let recorder = LinkRecorder()

        link.connect(invite: invite(), listener: recorder)
        try await hotspot.pendingJoin()(nil)

        #expect(await recorder.next() == .lost("The phone never got onto the table's Wi-Fi"))
        #expect(await socket.remaining() == [])
    }

    @Test
    func closingDuringANameCheckMakesNoSocket() async throws {
        let socket = SocketSpy()
        let (checks, asked) = AsyncStream.makeStream(of: (@Sendable (String?) -> Void).self)
        let hotspot = FakeHotspot(currentSsid: { asked.yield($0) })
        let link = HotspotLink(link: socket, hotspot: hotspot.system)

        link.connect(invite: invite(), listener: LinkRecorder())
        try await hotspot.pendingJoin()(nil)
        let answer = try #require(await checks.next())
        link.close()
        answer("table")
        // Waits until the link has handled the answer.
        link.close()

        #expect(await socket.remaining() == [])
    }

    @Test
    func aWifiThePhoneIsAlreadyOnCountsAsJoined() async throws {
        let socket = SocketSpy()
        // iOS doesn't tell the name of a Wi-Fi the user joined.
        let hotspot = FakeHotspot(currentSsid: { $0(nil) })
        let link = HotspotLink(link: socket, hotspot: hotspot.system)

        link.connect(invite: invite(), listener: LinkRecorder())
        let alreadyAssociated = NSError(
            domain: NEHotspotConfigurationErrorDomain,
            code: NEHotspotConfigurationError.alreadyAssociated.rawValue
        )
        try await hotspot.pendingJoin()(alreadyAssociated)

        #expect(await socket.connects.next() == "192.168.49.1")
    }

    @Test
    func aFailedJoinLosesTheLinkWithoutASocket() async throws {
        let socket = SocketSpy()
        let hotspot = FakeHotspot()
        let link = HotspotLink(link: socket, hotspot: hotspot.system)
        let recorder = LinkRecorder()

        link.connect(invite: invite(), listener: recorder)
        let denied = NSError(domain: "test", code: 1, userInfo: [NSLocalizedDescriptionKey: "Denied"])
        try await hotspot.pendingJoin()(denied)

        #expect(await recorder.next() == .lost("Couldn't join the table's Wi-Fi: Denied"))
        #expect(await socket.remaining() == [])
    }

    @Test
    func closingDuringTheJoinForgetsTheWifiAndMakesNoSocket() async throws {
        let socket = SocketSpy()
        let hotspot = FakeHotspot()
        let link = HotspotLink(link: socket, hotspot: hotspot.system)

        link.connect(invite: invite(), listener: LinkRecorder())
        let join = try await hotspot.pendingJoin()
        link.close()
        #expect(await hotspot.removals.next() == "table")

        // The system can still join afterwards, and that has to be undone too.
        join(nil)
        #expect(await hotspot.removals.next() == "table")
        #expect(await socket.remaining() == [])
    }
}
