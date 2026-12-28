package org.churchpresenter.server

import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.createApplicationPlugin
import io.ktor.server.response.respond

/**
 * Refuses a browser request made by a page this server did not serve: one whose `Origin` names a
 * different host from the one the request was sent to. It covers every route, the WebSockets and
 * the preflight included. The apps, Bitfocus Companion and another instance send no `Origin` and
 * are not affected.
 *
 * The scheme is left out of the comparison: through the tunnel the page is `https` and the request
 * arrives here as `http`.
 */
internal val SameOriginOnly = createApplicationPlugin("SameOriginOnly") {
    onCall { call ->
        val origin = call.request.headers[HttpHeaders.Origin] ?: return@onCall
        val host = call.request.headers[HttpHeaders.Host]
        if (!origin.substringAfter("://").equals(host, ignoreCase = true)) {
            call.respond(HttpStatusCode.Forbidden, """{"error":"cross-origin requests are not allowed"}""")
        }
    }
}
