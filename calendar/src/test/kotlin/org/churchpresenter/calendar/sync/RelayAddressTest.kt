package org.churchpresenter.calendar.sync

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** A relay address is used only as an `https://` address with a host; a call is reported by its route alone. */
class RelayAddressTest {

    @Test
    fun `only an https address with a host is a relay address`() {
        assertEquals("relay.example", relayUri("https://relay.example/i/abc").host)
        assertEquals("relay.example", relayUri("HTTPS://relay.example").host)
        listOf("http://relay.example", "https:///path", "relay.example", "ht tp://x", "").forEach { url ->
            assertFailsWith<RelayFailure.Misconfigured>(url) { relayUri(url) }
        }
    }

    @Test
    fun `a route keeps its words and hides every id and the query`() {
        val route = routeTemplate("https://relay.example/i/abc-123/services/9f3e?since=4")
        assertEquals("/i/{instance}/services/{id}", route)
        assertEquals("/health", routeTemplate("https://relay.example/health"))
        assertEquals("/", routeTemplate("https://relay.example"))
        assertEquals("/register/{id}", routeTemplate("https://relay.example/register/Desktop_42"))
    }
}
