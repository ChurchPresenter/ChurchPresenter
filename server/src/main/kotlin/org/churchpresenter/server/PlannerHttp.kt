package org.churchpresenter.server

import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.plugins.origin
import io.ktor.server.request.receiveText
import io.ktor.server.response.respondText
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.churchpresenter.calendar.sync.Sanitize
import org.churchpresenter.settings.utils.Constants
import java.time.LocalDate
import java.time.format.DateTimeParseException

/* The web planner's request and answer plumbing: the device id, the origin check, JSON in and out. */

private const val MIN_DEVICE_ID_CHARS = 32
private const val MAX_BODY_CHARS = 262_144

private val plannerJson = Json {
    encodeDefaults = true
    explicitNulls = false
    ignoreUnknownKeys = true
    classDiscriminator = "type"
}

/** The call's device id: long enough to be a secret, and not blocked; null when the call was answered. */
internal suspend fun ApplicationCall.plannerDeviceId(): String? {
    val clientId = request.headers[Constants.HEADER_DEVICE_ID].orEmpty()
    if (clientId.length < MIN_DEVICE_ID_CHARS || !Sanitize.isId(clientId)) {
        respondError(HttpStatusCode.BadRequest, "device_id_required")
        return null
    }
    return clientId
}

/**
 * Whether a browser's write comes from this page: its `Origin` names the host it was sent to. A
 * page on another site cannot then drive the planner through a browser that was let in.
 */
internal suspend fun ApplicationCall.sameOrigin(): Boolean {
    val origin = request.headers[HttpHeaders.Origin] ?: return true
    val host = request.headers[HttpHeaders.Host] ?: request.origin.serverHost
    if (origin.substringAfter("://") == host) return true
    respondError(HttpStatusCode.Forbidden, "bad_origin")
    return false
}

internal fun ApplicationCall.dateParam(name: String): LocalDate? = request.queryParameters[name]?.let {
    try {
        LocalDate.parse(it)
    } catch (_: DateTimeParseException) {
        null
    }
}

internal suspend fun <T> ApplicationCall.decodeBody(serializer: KSerializer<T>): T? {
    val text = receiveText().take(MAX_BODY_CHARS)
    return try {
        plannerJson.decodeFromString(serializer, text)
    } catch (_: SerializationException) {
        respondError(HttpStatusCode.BadRequest, "bad_body")
        null
    } catch (_: IllegalArgumentException) {
        respondError(HttpStatusCode.BadRequest, "bad_body")
        null
    }
}

internal suspend fun <T> ApplicationCall.respondJson(serializer: KSerializer<T>, value: T) =
    respondText(plannerJson.encodeToString(serializer, value), ContentType.Application.Json)

internal suspend fun ApplicationCall.respondError(status: HttpStatusCode, error: String) =
    respondText("""{"error":"$error"}""", ContentType.Application.Json, status)

/** The calendar folder is not known yet: the app has not handed it over. */
internal suspend fun ApplicationCall.respondNoCalendar() =
    respondError(HttpStatusCode.ServiceUnavailable, "no_calendar")
