package app.tabletalk.android

import java.net.InetAddress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HotspotAddressTest {
    @Test
    fun picksTheSiteLocalIpv4AddressThatAppeared() {
        val before = addresses("192.168.1.20")
        val now = addresses("192.168.1.20", "fe80::1", "fd00::2", "8.8.8.8", "192.168.43.1")

        assertEquals("192.168.43.1", chooseHotspotAddress(before, now, allowExisting = true)?.hostAddress)
    }

    @Test
    fun prefersTheRangeAndroidHotspotsUseWhenTwoAddressesAppear() {
        val now = addresses("10.1.2.3", "192.168.43.1")

        assertEquals("192.168.43.1", chooseHotspotAddress(emptySet(), now, allowExisting = false)?.hostAddress)
    }

    @Test
    fun takesAnAddressFromBeforeOnlyWhenAllowed() {
        val before = addresses("192.168.43.1")

        assertNull(chooseHotspotAddress(before, before, allowExisting = false))
        assertEquals("192.168.43.1", chooseHotspotAddress(before, before, allowExisting = true)?.hostAddress)
    }

    // Address literals only, so nothing is looked up.
    private fun addresses(vararg literals: String) = literals.map { InetAddress.getByName(it) }.toSet()
}
