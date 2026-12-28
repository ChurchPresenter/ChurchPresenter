package org.churchpresenter.server

import kotlin.test.Test
import kotlin.test.assertEquals

/** Whose address Q&A counts a question or a vote against. */
class ClientAddressTest {

    private val phone = "192.168.1.23"
    private val visitor = "203.0.113.7"

    @Test
    fun `a phone on the network cannot pass as someone else by sending the headers`() {
        assertEquals(phone, clientAddress(phone, tunnelHeader = visitor, forwardedFor = null))
        assertEquals(phone, clientAddress(phone, tunnelHeader = null, forwardedFor = visitor))
    }

    @Test
    fun `through the tunnel the visitor is the one Cloudflare names`() {
        listOf("127.0.0.1", "::1", "0:0:0:0:0:0:0:1").forEach { local ->
            assertEquals(visitor, clientAddress(local, tunnelHeader = visitor, forwardedFor = "198.51.100.9"), local)
        }
    }

    @Test
    fun `behind a proxy on this computer the visitor is the first one forwarded`() {
        assertEquals(visitor, clientAddress("127.0.0.1", tunnelHeader = null, forwardedFor = "$visitor, 198.51.100.9"))
    }

    @Test
    fun `with no usable header it is the connection's own address`() {
        assertEquals("127.0.0.1", clientAddress("127.0.0.1", tunnelHeader = null, forwardedFor = null))
        assertEquals("127.0.0.1", clientAddress("127.0.0.1", tunnelHeader = " ", forwardedFor = ""))
        assertEquals(phone, clientAddress(phone, tunnelHeader = null, forwardedFor = null))
    }
}
