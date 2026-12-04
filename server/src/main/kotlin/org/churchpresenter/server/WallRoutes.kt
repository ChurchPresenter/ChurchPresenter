package org.churchpresenter.server

import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receiveText
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import org.churchpresenter.settings.WallCommand
import org.churchpresenter.settings.utils.Constants

/**
 * POST /api/wall: a [WallCommand] -- a test card on or off, a cut to a saved arrangement, a tile
 * blanked. Dev mode only.
 */
internal fun Route.wallRoutes(server: CompanionServer, json: Json, scope: CoroutineScope) {
    post(Constants.ENDPOINT_WALL) {
        if (!call.allowedTo(server, DevicePermission.CONTROL_OUTPUT)) return@post
        if (!call.requireDevMode(server)) return@post
        val request = try {
            json.decodeFromString(WallCommand.serializer(), call.receiveText())
        } catch (_: Exception) {
            call.respond(HttpStatusCode.BadRequest, """{"ok":false,"reason":"invalid request body"}""")
            return@post
        }
        scope.launch { server.onWall.emit(request) }
        call.respondText("""{"ok":true}""", ContentType.Application.Json)
    }
}
