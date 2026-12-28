package org.churchpresenter.server

import io.ktor.http.HttpHeaders
import io.ktor.server.application.ApplicationCall

/** Cloudflare sets this, to the visitor's address, on everything it forwards through a tunnel. */
internal const val TUNNEL_HEADER = "CF-Connecting-IP"

/**
 * The address of whoever made this request, which Q&A keys its cooldown and votes on: the one a
 * tunnel or proxy on this computer names, else the one the connection came from.
 */
internal fun ApplicationCall.clientAddress(): String = clientAddress(
    socketAddress = request.local.remoteAddress,
    tunnelHeader = request.headers[TUNNEL_HEADER],
    forwardedFor = request.headers[HttpHeaders.XForwardedFor],
)

/**
 * The headers count only on a connection from this computer, where the tunnel arrives. Anyone else
 * can write what they like in them, and a new address each time would be a new person each time.
 */
internal fun clientAddress(socketAddress: String, tunnelHeader: String?, forwardedFor: String?): String {
    if (!isLoopback(socketAddress)) return socketAddress
    return tunnelHeader?.trim()?.ifEmpty { null }
        ?: forwardedFor?.substringBefore(',')?.trim()?.ifEmpty { null }
        ?: socketAddress
}

private fun isLoopback(address: String): Boolean =
    address.startsWith("127.") || address == "::1" || address == "0:0:0:0:0:0:0:1"
