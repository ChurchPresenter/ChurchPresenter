package org.churchpresenter.server

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LocalAddressTest {

    private val atem = LocalAddress("en5", "172.28.144.50")
    private val lan = LocalAddress("en7", "192.168.5.5")
    private val vpn = LocalAddress("utun3", "10.8.0.2", pointToPoint = true)

    @Test
    fun `the default route's address wins over an interface listed earlier`() {
        assertEquals(lan.address, chooseLocalAddress(listOf(atem, lan), routed = lan.address))
    }

    @Test
    fun `the default route's address wins over a better ranked name`() {
        val direct = LocalAddress("en0", "172.28.144.50")
        assertEquals(lan.address, chooseLocalAddress(listOf(direct, lan), routed = lan.address))
    }

    @Test
    fun `a VPN holding the default route is passed over`() {
        assertEquals(lan.address, chooseLocalAddress(listOf(vpn, lan), routed = vpn.address))
    }

    @Test
    fun `a tunnel is known by its name or by being point to point`() {
        val byName = LocalAddress("tailscale0", "100.64.0.1")
        val byLink = LocalAddress("net4", "10.0.0.9", pointToPoint = true)
        assertEquals(lan.address, chooseLocalAddress(listOf(byName, lan), routed = byName.address))
        assertEquals(lan.address, chooseLocalAddress(listOf(byLink, lan), routed = byLink.address))
    }

    @Test
    fun `without a default route the interface names decide`() {
        val ordered = listOf("eth0", "en0", "en1", "wlan0", "bridge0")
            .mapIndexed { index, name -> LocalAddress(name, "192.168.1.${index + 1}") }
        ordered.indices.forEach { first ->
            val candidates = ordered.drop(first).reversed()
            assertEquals(ordered[first].address, chooseLocalAddress(candidates, routed = null))
        }
        assertEquals("192.168.1.4", chooseLocalAddress(listOf(LocalAddress("wifi0", "192.168.1.4")), null))
    }

    @Test
    fun `a routed address no interface has is ignored`() {
        assertEquals(lan.address, chooseLocalAddress(listOf(lan), routed = "0.0.0.0"))
    }

    @Test
    fun `a self assigned address loses to an assigned one`() {
        val selfAssigned = LocalAddress("en0", "169.254.10.20")
        assertEquals(lan.address, chooseLocalAddress(listOf(selfAssigned, lan), routed = null))
    }

    @Test
    fun `a self assigned address or a VPN is still used when there is nothing else`() {
        val selfAssigned = LocalAddress("en0", "169.254.10.20")
        assertEquals(selfAssigned.address, chooseLocalAddress(listOf(vpn, selfAssigned), routed = null))
        assertEquals(vpn.address, chooseLocalAddress(listOf(vpn), routed = vpn.address))
    }

    @Test
    fun `no candidates gives nothing`() {
        assertNull(chooseLocalAddress(emptyList(), routed = null))
    }

    @Test
    fun `the addresses offered start with the automatic one`() {
        val offered = orderedAddresses(listOf(atem, lan), automatic = lan.address)

        assertEquals(listOf(lan.address, atem.address), offered.map { it.host })
        assertEquals(listOf(true, false), offered.map { it.isAutomatic })
    }

    @Test
    fun `this computer's addresses are read, with at most one automatic`() {
        assertEquals(true, serverAddresses().count { it.isAutomatic } <= 1)
    }
}
