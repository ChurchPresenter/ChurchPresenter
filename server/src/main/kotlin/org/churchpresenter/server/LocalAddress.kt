package org.churchpresenter.server

import java.io.IOException
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface

private const val IFACE_RANK_WIFI = 3
private const val IFACE_RANK_OTHER = 10

/** An address in TEST-NET-1: no host has it, so the route to it is the default route. */
private val OFF_LINK_ADDRESS = byteArrayOf(192.toByte(), 0, 2, 1)
private const val DISCARD_PORT = 9

private val TUNNEL_PREFIXES = listOf("utun", "tun", "tap", "ppp", "wg", "ipsec", "tailscale", "zt")

/** One IPv4 address of an interface that is up. */
internal data class LocalAddress(
    val interfaceName: String,
    val address: String,
    val pointToPoint: Boolean = false,
) {
    val isTunnel: Boolean
        get() = pointToPoint || TUNNEL_PREFIXES.any { interfaceName.lowercase().startsWith(it) }

    /** Self-assigned (169.254.x.x): nothing handed this interface an address. */
    val isLinkLocal: Boolean get() = address.startsWith("169.254.")
}

/** An address the Server URL can show: [host], on the interface the system calls [interfaceName]. */
data class ServerAddress(val interfaceName: String, val host: String, val isAutomatic: Boolean)

/** Every address the Server URL can show, the automatically chosen one first. Blocking. */
fun serverAddresses(): List<ServerAddress> {
    val candidates = localAddresses()
    return orderedAddresses(candidates, chooseLocalAddress(candidates, defaultRouteAddress()))
}

internal fun orderedAddresses(candidates: List<LocalAddress>, automatic: String?): List<ServerAddress> =
    candidates
        .map { ServerAddress(it.interfaceName, it.address, isAutomatic = it.address == automatic) }
        .sortedByDescending { it.isAutomatic }

/**
 * Returns the local IPv4 address other devices most likely reach this computer on, for the Server
 * URL and the signage advertisement. The server itself listens on every interface.
 */
internal fun localIpAddress(): String =
    chooseLocalAddress(localAddresses(), defaultRouteAddress()) ?: "localhost"

/**
 * Picks from [candidates] the one the default route leaves by ([routed]), unless that is a VPN.
 *
 * A link with no router (an ATEM or camera plugged straight in) never holds the default route,
 * wherever the system lists it. Without a usable [routed] address the interface names decide:
 * wired Ethernet (eth*, macOS en0), other en*, WiFi, everything else; then self-assigned
 * addresses, then tunnels.
 */
internal fun chooseLocalAddress(candidates: List<LocalAddress>, routed: String?): String? {
    val onDefaultRoute = candidates.firstOrNull { it.address == routed && !it.isTunnel }
    val best = onDefaultRoute ?: candidates.minWithOrNull(
        compareBy<LocalAddress>({ it.isTunnel }, { it.isLinkLocal }, { interfaceRank(it.interfaceName) }),
    )
    return best?.address
}

private fun interfaceRank(interfaceName: String): Int {
    val name = interfaceName.lowercase()
    return when {
        name.startsWith("eth") -> 0 // Linux wired
        name == "en0" -> 1 // macOS primary (usually wired on desktops)
        name.startsWith("en") -> 2 // macOS secondary (WiFi is typically en1+)
        name.startsWith("wlan") || name.startsWith("wifi") -> IFACE_RANK_WIFI
        else -> IFACE_RANK_OTHER // VPNs, bridges, docker, etc.
    }
}

private fun localAddresses(): List<LocalAddress> = try {
    NetworkInterface.getNetworkInterfaces().asSequence()
        .filter { iface -> iface.isUp && !iface.isLoopback && !iface.isVirtual }
        .flatMap { iface ->
            iface.inetAddresses.asSequence()
                .filter { it is Inet4Address && !it.isLoopbackAddress }
                .map { LocalAddress(iface.name, it.hostAddress, iface.isPointToPoint) }
        }
        .toList()
} catch (_: IOException) {
    emptyList()
}

/**
 * The address the system would send from to reach another network, or null without a default
 * route. Connecting a UDP socket only looks the route up; nothing is sent.
 */
private fun defaultRouteAddress(): String? = try {
    DatagramSocket().use { socket ->
        socket.connect(InetSocketAddress(InetAddress.getByAddress(OFF_LINK_ADDRESS), DISCARD_PORT))
        socket.localAddress.hostAddress
    }
} catch (_: IOException) {
    null
}
