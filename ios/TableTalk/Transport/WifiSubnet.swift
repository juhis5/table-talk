import Darwin
import Foundation
import Network

/// Whether this phone's Wi-Fi has an IPv4 address in the same subnet as `hostAddress`.
///
/// iOS doesn't report whether a requested hotspot was really joined, and reading the network's name
/// takes another entitlement. The host's own subnet answers it without one.
func wifiReaches(_ hostAddress: String) -> Bool {
    guard let host = IPv4Address(hostAddress) else { return false }
    var interfaces: UnsafeMutablePointer<ifaddrs>?
    guard getifaddrs(&interfaces) == 0, let first = interfaces else { return false }
    defer { freeifaddrs(first) }
    return sequence(first: first, next: { $0.pointee.ifa_next }).contains { entry in
        let interface = entry.pointee
        // en0 is the iPhone's Wi-Fi.
        guard String(cString: interface.ifa_name) == "en0",
            let address = ipv4Address(interface.ifa_addr),
            let mask = ipv4Address(interface.ifa_netmask)
        else { return false }
        return sameSubnet(host, address, mask: mask)
    }
}

func sameSubnet(_ one: IPv4Address, _ other: IPv4Address, mask: IPv4Address) -> Bool {
    zip(zip(one.rawValue, other.rawValue), mask.rawValue).allSatisfy { pair, mask in
        pair.0 & mask == pair.1 & mask
    }
}

private func ipv4Address(_ socketAddress: UnsafeMutablePointer<sockaddr>?) -> IPv4Address? {
    guard let socketAddress, Int32(socketAddress.pointee.sa_family) == AF_INET else { return nil }
    return socketAddress.withMemoryRebound(to: sockaddr_in.self, capacity: 1) { address in
        withUnsafeBytes(of: address.pointee.sin_addr) { IPv4Address(Data($0)) }
    }
}
