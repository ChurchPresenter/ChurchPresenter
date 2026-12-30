package org.churchpresenter.server

import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.withCharset
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

/**
 * The verse on screen as XML, for vMix titles. Open to the local network without a key while
 * switched on, since a vMix data source cannot send one; never through the tunnel.
 */
internal fun Route.bibleXmlRoutes(server: CompanionServer) {
    get("/api/live/bible.xml") {
        if (!server.bibleXmlEnabled || call.request.headers[TUNNEL_HEADER] != null) {
            call.respond(HttpStatusCode.NotFound, "Not found")
            return@get
        }
        call.response.header(HttpHeaders.CacheControl, "no-store")
        call.response.header("X-Content-Type-Options", "nosniff")
        call.respondText(bibleXml(server.liveBibleTexts), ContentType.Application.Xml.withCharset(Charsets.UTF_8))
    }
}
