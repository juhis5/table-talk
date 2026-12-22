import Network
import Testing

@testable import TableTalk

struct WifiSubnetTest {
    @Test
    func theMaskDecidesWhetherAnAddressIsInTheHostsSubnet() throws {
        let host = try #require(IPv4Address("192.168.49.1"))
        let sameNetwork = try #require(IPv4Address("192.168.49.77"))
        let venue = try #require(IPv4Address("192.168.1.77"))
        let narrow = try #require(IPv4Address("255.255.255.0"))
        let wide = try #require(IPv4Address("255.255.0.0"))

        #expect(sameSubnet(host, sameNetwork, mask: narrow))
        #expect(!sameSubnet(host, venue, mask: narrow))
        #expect(sameSubnet(host, venue, mask: wide))
    }
}
