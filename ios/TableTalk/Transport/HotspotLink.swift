import Foundation
import NetworkExtension
import Shared

private let joinedCheckInterval = DispatchTimeInterval.milliseconds(250)

/// The system's hotspot calls, so tests can stand in for them.
struct HotspotSystem: Sendable {
    typealias Completion = @Sendable ((any Error)?) -> Void

    /// Asks to join the network; an empty password means an open one.
    let join: @Sendable (_ ssid: String, _ password: String, _ completion: @escaping Completion) -> Void
    /// Forgets the network, so the phone leaves it and doesn't rejoin later.
    let remove: @Sendable (_ ssid: String) -> Void
    /// Whether the phone's Wi-Fi is on the host's network.
    let reaches: @Sendable (_ hostAddress: String) -> Bool

    static let device = HotspotSystem(
        join: { ssid, password, completion in
            let configuration =
                password.isEmpty
                ? NEHotspotConfiguration(ssid: ssid)
                : NEHotspotConfiguration(ssid: ssid, passphrase: password, isWEP: false)
            // joinOnce would leave the network once the app has been in the background, such as
            // behind the lock screen, so it stays off (docs/research/PRIOR-ART.md, "The iOS join").
            configuration.joinOnce = false
            NEHotspotConfigurationManager.shared.apply(configuration, completionHandler: completion)
        },
        remove: { ssid in
            NEHotspotConfigurationManager.shared.removeConfiguration(forSSID: ssid)
        },
        reaches: wifiReaches
    )
}

// Sendable is safe: `link` is a `let` whose calls are thread-safe, and the mutable state, including
// the Kotlin values that aren't Sendable, is only touched on `queue`.
/// A `DatagramLink` that joins the table's Wi-Fi first and then connects `link` over it.
final class HotspotLink: NSObject, DatagramLink, @unchecked Sendable {
    // Long enough for the phone to leave another Wi-Fi and get an address from the table's.
    static let networkLimit = Duration.seconds(30)

    private struct Attempt {
        let id: UUID
        let invite: InviteHotspot
        let listener: any DatagramLinkListener
    }

    private let link: any DatagramLink
    private let hotspot: HotspotSystem
    private let joinedLimit: Duration
    private let queue = DispatchQueue(label: "app.tabletalk.transport.hotspot")
    /// The join still waiting for the system, or for the phone to be on the network.
    private var joining: Attempt?
    /// The network asked for and not yet removed.
    private var configuredSsid: String?

    /// - Parameter joinedLimit: How long the phone may take to be on the network once iOS accepts it.
    init(
        link: any DatagramLink = UdpLink(),
        hotspot: HotspotSystem = .device,
        joinedLimit: Duration = HotspotLink.networkLimit
    ) {
        self.link = link
        self.hotspot = hotspot
        self.joinedLimit = joinedLimit
    }

    func connect(invite: InviteHotspot, listener: any DatagramLinkListener) {
        queue.sync {
            link.close()
            if configuredSsid != invite.ssid { removeConfiguration() }
            configuredSsid = invite.ssid
            let id = UUID()
            joining = Attempt(id: id, invite: invite, listener: listener)
            let ssid = invite.ssid
            hotspot.join(ssid, invite.password) { [weak self] error in
                guard let self else { return }
                let failure = Self.failure(of: error)
                queue.async { self.joined(ssid, attempt: id, failure: failure) }
            }
        }
    }

    func send(bytes: UnsafeMutableRawPointer, count: Int32) {
        link.send(bytes: bytes, count: count)
    }

    func close() {
        queue.sync {
            joining = nil
            link.close()
            removeConfiguration()
        }
    }

    private func joined(_ ssid: String, attempt id: UUID, failure: String?) {
        guard let attempt = joining, attempt.id == id else {
            // A join that succeeds after close() would otherwise stay configured.
            if failure == nil, ssid != configuredSsid { hotspot.remove(ssid) }
            return
        }
        if let failure {
            joining = nil
            attempt.listener.onLost(reason: "Couldn't join the table's Wi-Fi: \(failure)")
        } else {
            connectOnceOnNetwork(attempt: id, until: ContinuousClock.now + joinedLimit)
        }
    }

    // iOS reports success once it accepts the configuration, which can be before the phone is on the
    // network or, if it stays on another Wi-Fi, without it ever getting there.
    private func connectOnceOnNetwork(attempt id: UUID, until limit: ContinuousClock.Instant) {
        guard let attempt = joining, attempt.id == id else { return }
        if hotspot.reaches(attempt.invite.hostAddress) {
            joining = nil
            link.connect(invite: attempt.invite, listener: attempt.listener)
        } else if ContinuousClock.now >= limit {
            joining = nil
            attempt.listener.onLost(reason: "The phone never got onto the table's Wi-Fi")
        } else {
            queue.asyncAfter(deadline: .now() + joinedCheckInterval) { [weak self] in
                self?.connectOnceOnNetwork(attempt: id, until: limit)
            }
        }
    }

    private func removeConfiguration() {
        guard let ssid = configuredSsid else { return }
        configuredSsid = nil
        hotspot.remove(ssid)
    }

    private static func failure(of error: (any Error)?) -> String? {
        guard let error else { return nil }
        let details = error as NSError
        let isAlreadyJoined =
            details.domain == NEHotspotConfigurationErrorDomain
            && details.code == NEHotspotConfigurationError.alreadyAssociated.rawValue
        return isAlreadyJoined ? nil : error.localizedDescription
    }
}
