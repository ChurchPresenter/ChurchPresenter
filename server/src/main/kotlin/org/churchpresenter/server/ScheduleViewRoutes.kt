package org.churchpresenter.server

import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import kotlinx.serialization.json.Json

/** Cloudflare adds this to everything it forwards through a tunnel. */
private const val TUNNEL_HEADER = "CF-Connecting-IP"

private const val PAGE_POLICY = "default-src 'none'; script-src 'unsafe-inline'; " +
    "style-src 'unsafe-inline'; connect-src 'self'; base-uri 'none'; form-action 'none'"

/**
 * The read-only schedule page and the data it polls. Open to the local network without a key while
 * switched on; never through the tunnel, which would put it on the internet.
 */
internal fun Route.scheduleViewRoutes(server: CompanionServer, json: Json) {
    get("/schedule/view") {
        if (!server.admitScheduleView(call)) return@get
        call.response.header("Content-Security-Policy", PAGE_POLICY)
        call.respondText(scheduleViewPageHtml(), ContentType.Text.Html)
    }

    get("/schedule/view/data") {
        if (!server.admitScheduleView(call)) return@get
        call.respondText(
            json.encodeToString(ScheduleViewResponse.serializer(), ScheduleViewResponse(server.scheduleViewRows)),
            ContentType.Application.Json,
        )
    }
}

/** Whether to answer [call]; one refused is told the page is not there. */
private suspend fun CompanionServer.admitScheduleView(call: ApplicationCall): Boolean {
    if (!scheduleViewEnabled || call.request.headers[TUNNEL_HEADER] != null) {
        call.respond(HttpStatusCode.NotFound, "Not found")
        return false
    }
    call.response.header(HttpHeaders.CacheControl, "no-store")
    call.response.header("X-Content-Type-Options", "nosniff")
    return true
}
