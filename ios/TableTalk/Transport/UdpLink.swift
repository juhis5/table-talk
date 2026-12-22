import Foundation
import Network
import Shared

// To be ready and hear from the host. Leaves the user time to answer the Local Network prompt.
private let firstDatagramLimit = DispatchTimeInterval.seconds(30)
// Keeps a socket error that repeats from spinning the receive loop.
private let receiveRetryDelay = DispatchTimeInterval.milliseconds(100)

// Sendable is safe: the parameters closure is Sendable, and the mutable state, including the Kotlin
// listener that isn't Sendable, is only touched on `queue`.
/// A `DatagramLink` over a UDP `NWConnection`.
final class UdpLink: NSObject, DatagramLink, @unchecked Sendable {
    // docs/PROTOCOL.md, Delivery: the host sends a welcome at least every second, so this much quiet
    // means it is gone. UDP has no disconnect of its own.
    static let hostSilenceLimit = Duration.seconds(5)

    private let parameters: @Sendable () -> NWParameters
    private let silenceLimit: Duration
    private let queue = DispatchQueue(label: "app.tabletalk.transport.udp")
    private var connection: NWConnection?
    private var listener: (any DatagramLinkListener)?
    /// Loses the link when it fires: waiting for the host's first datagram, then for each next one.
    private var deadline: (any DispatchSourceTimer)?
    private var isConnected = false
    private var hasHeardHost = false

    /// - Parameters:
    ///   - parameters: Makes each connection's parameters.
    ///   - silenceLimit: How long the host may be quiet, after its first datagram, before the link is lost.
    init(
        parameters: @escaping @Sendable () -> NWParameters = UdpLink.voiceOverWifi,
        silenceLimit: Duration = UdpLink.hostSilenceLimit
    ) {
        self.parameters = parameters
        self.silenceLimit = silenceLimit
    }

    /// UDP for voice, kept on Wi-Fi: a hotspot has no internet, so iOS would prefer cellular.
    static func voiceOverWifi() -> NWParameters {
        let parameters = NWParameters.udp
        parameters.requiredInterfaceType = .wifi
        parameters.serviceClass = .interactiveVoice
        return parameters
    }

    func connect(invite: InviteHotspot, listener: any DatagramLinkListener) {
        queue.sync {
            drop()
            guard let number = UInt16(exactly: invite.port), let port = NWEndpoint.Port(rawValue: number) else {
                listener.onLost(reason: "The invite has no usable port")
                return
            }
            let connection = NWConnection(host: NWEndpoint.Host(invite.hostAddress), port: port, using: parameters())
            self.connection = connection
            self.listener = listener
            connection.stateUpdateHandler = { [weak self, weak connection] state in
                guard let self, let connection, connection === self.connection else { return }
                self.stateChanged(to: state, of: connection)
            }
            startDeadline()
            connection.start(queue: queue)
        }
    }

    func send(bytes: UnsafeMutableRawPointer, count: Int32) {
        let datagram = Data(bytes: bytes, count: Int(count))
        queue.async { [self] in
            // A lost datagram is expected over UDP, so there is nothing to do on completion.
            connection?.send(content: datagram, completion: .idempotent)
        }
    }

    func close() {
        queue.sync { drop() }
    }

    private func stateChanged(to state: NWConnection.State, of connection: NWConnection) {
        switch state {
        case .ready:
            guard !isConnected else { return }
            isConnected = true
            listener?.onConnected()
            receive(on: connection)
        case .failed(let error):
            lose("The connection to the host failed: \(error.localizedDescription)")
        case .cancelled:
            lose("The system closed the connection to the host")
        default:
            break
        }
    }

    private func receive(on connection: NWConnection) {
        connection.receiveMessage { [weak self, weak connection] content, _, _, error in
            guard let self, let connection, connection === self.connection else { return }
            if let content, !content.isEmpty { self.deliver(content) }
            guard error != nil else {
                self.receive(on: connection)
                return
            }
            self.queue.asyncAfter(deadline: .now() + receiveRetryDelay) { [weak self, weak connection] in
                guard let self, let connection, connection === self.connection else { return }
                self.receive(on: connection)
            }
        }
    }

    private func deliver(_ datagram: Data) {
        hasHeardHost = true
        deadline?.schedule(deadline: .now() + silenceLimit.timeInterval)
        datagram.withUnsafeBytes { buffer in
            guard let start = buffer.baseAddress else { return }
            listener?.onReceived(bytes: UnsafeMutableRawPointer(mutating: start), count: Int32(buffer.count))
        }
    }

    private func startDeadline() {
        let timer = DispatchSource.makeTimerSource(queue: queue)
        timer.schedule(deadline: .now() + firstDatagramLimit)
        timer.setEventHandler { [weak self] in
            self?.deadlinePassed()
        }
        timer.resume()
        deadline = timer
    }

    private func deadlinePassed() {
        if hasHeardHost {
            lose("The host went quiet")
        } else if isConnected {
            lose("The host never answered")
        } else if connection?.currentPath?.unsatisfiedReason == .localNetworkDenied {
            lose("Table-talk isn't allowed to use the Local Network. Allow it in Settings")
        } else {
            lose("The host couldn't be reached over Wi-Fi")
        }
    }

    private func lose(_ reason: String) {
        let listener = listener
        drop()
        listener?.onLost(reason: reason)
    }

    private func drop() {
        deadline?.cancel()
        deadline = nil
        connection?.cancel()
        connection = nil
        listener = nil
        isConnected = false
        hasHeardHost = false
    }
}

extension Duration {
    fileprivate var timeInterval: TimeInterval {
        let (seconds, attoseconds) = components
        return TimeInterval(seconds) + TimeInterval(attoseconds) * 1e-18
    }
}
