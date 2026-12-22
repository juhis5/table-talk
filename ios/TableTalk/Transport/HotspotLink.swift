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
    /// Whether the phone's Wi-Fi has an address in the host's subnet.
    let reaches: @Sendable (_ hostAddress: String) -> Bool
    /// Reports the name of the Wi-Fi the phone is on, or `nil` for one this app didn't set up.
    let currentSsid: @Sendable (_ completion: @escaping @Sendable (String?) -> Void) -> Void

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
        reaches: wifiReaches,
        currentSsid: { completion in
            NEHotspotNetwork.fetchCurrent { completion($0?.ssid) }
        }
    )
}

// Sendable is safe: `link` is a `let` whose calls are thread-safe, and the mutable state, including
// the Kotlin values that aren't Sendable, is only touched on `queue`.
/// A `DatagramLink` that joins the table's Wi-Fi first and then connects `link` over it.
final class HotspotLink: NSObject, DatagramLink, @unchecked Sendable {
    // Long enough for the phone to leave another Wi-Fi and get an address from the table's.
    static let networkLimit = Duration.seconds(30)

    private enum JoinOutcome {
        case accepted
        case alreadyOn
        case failed(String)

        var isFailure: Bool {
            if case .failed = self { true } else { false }
        }
    }

    private struct Attempt {
        let id: UUID
        let invite: InviteHotspot
        let listener: any DatagramLinkListener
        /// Whether iOS said the phone was already on the invite's Wi-Fi, so its name isn't checked.
        var isKnownToBeOnWifi = false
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
                let outcome = Self.outcome(of: error)
                queue.async { self.joined(ssid, attempt: id, outcome: outcome) }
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

    private func joined(_ ssid: String, attempt id: UUID, outcome: JoinOutcome) {
        guard joining?.id == id else {
            // A join that succeeds after close() would otherwise stay configured.
            if !outcome.isFailure, ssid != configuredSsid { hotspot.remove(ssid) }
            return
        }
        switch outcome {
        case .failed(let reason):
            lose("Couldn't join the table's Wi-Fi: \(reason)")
            return
        case .accepted:
            break
        case .alreadyOn:
            // Known from here only: iOS hides the name of a Wi-Fi the user joined.
            joining?.isKnownToBeOnWifi = true
        }
        // Set apart from the checks, so a check that never answers can't hold up the join.
        queue.asyncAfter(deadline: .now() + joinedLimit.timeInterval) { [weak self] in
            guard let self, joining?.id == id else { return }
            lose("The phone never got onto the table's Wi-Fi")
        }
        connectOnceOnNetwork(attempt: id)
    }

    // iOS reports success once it accepts the configuration, which can be before the phone is on the
    // network or, if it stays on another Wi-Fi, without it ever getting there. That other Wi-Fi can
    // use the host's subnet too, so every check takes the name as well as the address, unless iOS
    // said the phone was already on the invite's Wi-Fi.
    // The phone can still change Wi-Fi between the check and the socket: iOS can't tie a socket to
    // a named network.
    private func connectOnceOnNetwork(attempt id: UUID) {
        guard let attempt = joining, attempt.id == id else { return }
        if attempt.isKnownToBeOnWifi {
            connectOrCheckAgain(isOnWifi: true, attempt: id)
            return
        }
        let expected = attempt.invite.ssid
        hotspot.currentSsid { [weak self] ssid in
            guard let self else { return }
            queue.async { self.connectOrCheckAgain(isOnWifi: ssid == expected, attempt: id) }
        }
    }

    private func connectOrCheckAgain(isOnWifi: Bool, attempt id: UUID) {
        guard let attempt = joining, attempt.id == id else { return }
        if isOnWifi, hotspot.reaches(attempt.invite.hostAddress) {
            joining = nil
            link.connect(invite: attempt.invite, listener: attempt.listener)
        } else {
            checkAgain(attempt: id)
        }
    }

    private func checkAgain(attempt id: UUID) {
        queue.asyncAfter(deadline: .now() + joinedCheckInterval) { [weak self] in
            self?.connectOnceOnNetwork(attempt: id)
        }
    }

    private func lose(_ reason: String) {
        let listener = joining?.listener
        joining = nil
        listener?.onLost(reason: reason)
    }

    private func removeConfiguration() {
        guard let ssid = configuredSsid else { return }
        configuredSsid = nil
        hotspot.remove(ssid)
    }

    private static func outcome(of error: (any Error)?) -> JoinOutcome {
        guard let error else { return .accepted }
        let details = error as NSError
        let isAlreadyOn =
            details.domain == NEHotspotConfigurationErrorDomain
            && details.code == NEHotspotConfigurationError.alreadyAssociated.rawValue
        return isAlreadyOn ? .alreadyOn : .failed(error.localizedDescription)
    }
}
