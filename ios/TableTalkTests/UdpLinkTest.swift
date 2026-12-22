import Foundation
import Network
import Shared
import Testing

@testable import TableTalk

/// A UDP socket on this machine that plays the host.
private final class HostSocket: Sendable {
    let datagrams: AsyncStream<(Data, NWConnection)>
    private let ports: AsyncStream<UInt16>
    private let listener: NWListener

    init() throws {
        let listener = try NWListener(using: .udp, on: .any)
        let (datagrams, received) = AsyncStream.makeStream(of: (Data, NWConnection).self)
        let (ports, ready) = AsyncStream.makeStream(of: UInt16.self)
        let queue = DispatchQueue(label: "app.tabletalk.tests.host")
        listener.newConnectionHandler = { connection in
            connection.start(queue: queue)
            connection.receiveMessage { data, _, _, _ in
                if let data {
                    received.yield((data, connection))
                } else {
                    received.finish()
                }
            }
        }
        listener.stateUpdateHandler = { [weak listener] state in
            if case .ready = state, let port = listener?.port { ready.yield(port.rawValue) }
        }
        listener.start(queue: queue)
        self.listener = listener
        self.datagrams = datagrams
        self.ports = ports
    }

    deinit {
        listener.cancel()
    }

    func invite() async throws -> InviteHotspot {
        let port = try #require(await ports.next())
        return InviteHotspot(ssid: "table", password: "", hostAddress: "127.0.0.1", port: Int32(port))
    }
}

private func send(_ bytes: [UInt8], over connection: NWConnection) {
    connection.send(content: Data(bytes), completion: .idempotent)
}

private func send(_ bytes: [UInt8], over link: any DatagramLink) {
    var bytes = bytes
    let count = Int32(bytes.count)
    bytes.withUnsafeMutableBytes { buffer in
        guard let start = buffer.baseAddress else { return }
        link.send(bytes: start, count: count)
    }
}

/// Connects a link to `host` and sends one datagram, so the host learns where to reply.
private func greet(
    _ host: HostSocket, with link: UdpLink, recorder: LinkRecorder
) async throws -> NWConnection {
    let invite = try await host.invite()
    link.connect(invite: invite, listener: recorder)
    try #require(await recorder.next() == .connected)
    send([1, 2, 3], over: link)
    let (data, guest) = try #require(await host.datagrams.next())
    #expect(data == Data([1, 2, 3]))
    return guest
}

@Suite(.timeLimit(.minutes(1)))
struct UdpLinkTest {
    private func makeLink(silenceLimit: Duration = .seconds(30)) -> UdpLink {
        // Loopback isn't Wi-Fi, so these leave the interface open.
        UdpLink(parameters: { .udp }, silenceLimit: silenceLimit)
    }

    @Test
    func aDatagramGoesToTheHostAndItsReplyComesBack() async throws {
        let host = try HostSocket()
        defer { withExtendedLifetime(host) {} }
        let link = makeLink()
        let recorder = LinkRecorder()

        let guest = try await greet(host, with: link, recorder: recorder)
        send([4, 5], over: guest)

        #expect(await recorder.next() == .received(Data([4, 5])))
        link.close()
    }

    @Test
    func aHostThatGoesQuietIsLost() async throws {
        let host = try HostSocket()
        defer { withExtendedLifetime(host) {} }
        let link = makeLink(silenceLimit: .milliseconds(200))
        let recorder = LinkRecorder()

        let guest = try await greet(host, with: link, recorder: recorder)
        send([4], over: guest)

        #expect(await recorder.next() == .received(Data([4])))
        #expect(await recorder.next() == .lost("The host went quiet"))
    }

    @Test
    func aClosedLinkReportsNothingMore() async throws {
        let host = try HostSocket()
        defer { withExtendedLifetime(host) {} }
        let closed = makeLink(silenceLimit: .seconds(2))
        let recorder = LinkRecorder()
        let guest = try await greet(host, with: closed, recorder: recorder)
        send([4], over: guest)
        #expect(await recorder.next() == .received(Data([4])))

        closed.close()
        send([5], over: guest)
        // A second link that goes quiet shows that the first one's silence limit has passed too.
        let other = try HostSocket()
        defer { withExtendedLifetime(other) {} }
        let witness = makeLink(silenceLimit: .seconds(2))
        let witnessed = LinkRecorder()
        let otherGuest = try await greet(other, with: witness, recorder: witnessed)
        send([6], over: otherGuest)
        #expect(await witnessed.next() == .received(Data([6])))
        #expect(await witnessed.next() == .lost("The host went quiet"))

        #expect(await recorder.remaining() == [])
    }
}
