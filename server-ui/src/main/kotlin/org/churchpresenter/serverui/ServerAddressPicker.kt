package org.churchpresenter.serverui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.churchpresenter.server.ServerAddress
import org.churchpresenter.server.serverAddresses

/** This computer's addresses, read again whenever [serverUrl] changes. Empty unless [enabled]. */
@Composable
internal fun rememberServerAddresses(enabled: Boolean, serverUrl: String): List<ServerAddress> {
    val addresses by produceState(emptyList<ServerAddress>(), enabled, serverUrl) {
        value = if (enabled) withContext(Dispatchers.IO) { serverAddresses() } else emptyList()
    }
    return addresses
}

/**
 * The Host Override for the address after [shownHost] in [addresses]: blank for the automatic one,
 * so that choosing it keeps following the network. Starts over when [shownHost] is not listed.
 */
internal fun nextHostOverride(addresses: List<ServerAddress>, shownHost: String): String {
    val next = addresses[(addresses.indexOfFirst { it.host == shownHost } + 1) % addresses.size]
    return if (next.isAutomatic) "" else next.host
}
