package org.churchpresenter.server

import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.response.header
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import org.churchpresenter.calendar.sync.Sanitize
import java.time.LocalDate

private const val TUNNEL_HEADER = "CF-Connecting-IP"
private const val PAGE_POLICY = "default-src 'none'; script-src 'unsafe-inline'; " +
    "style-src 'unsafe-inline'; connect-src 'self'; img-src 'self' data:; base-uri 'none'; form-action 'none'"
private const val MAX_DEVICE_NAME_CHARS = 80
private const val CONNECT_WAIT_MS = 120_000L
private const val DEFAULT_RANGE_DAYS = 42L

/**
 * The web planner: a page another computer on the church network opens to plan Calendar services
 * with the whole library in front of it. Local network only: a request through the tunnel is told
 * the page is not there. See "Web Planner" in `COMPANION_API.md`.
 */
internal fun Route.plannerRoutes(server: CompanionServer) {
    get("/planner") {
        if (!server.admitPlanner(call)) return@get
        call.response.header("Content-Security-Policy", PAGE_POLICY)
        call.respondText(plannerPageHtml(), ContentType.Text.Html)
    }

    get("/api/planner/strings") {
        if (!server.admitPlanner(call)) return@get
        call.respondJson(MapSerializer(String.serializer(), String.serializer()), server.planner.strings)
    }

    post("/api/planner/connect") {
        if (!server.admitPlanner(call) || !server.checkApiKey(call)) return@post
        val clientId = call.plannerDeviceId() ?: return@post
        if (!call.sameOrigin()) return@post
        call.connectPlanner(server, clientId)
    }

    plannerReadRoutes(server)

    post("/api/planner/edit") {
        val clientId = server.admitPlannerDevice(call) ?: return@post
        if (!call.sameOrigin()) return@post
        if (!server.permits(clientId, DevicePermission.PLAN_CALENDAR)) {
            call.respondError(HttpStatusCode.Forbidden, "not_permitted")
            return@post
        }
        val edit = call.decodeBody(PlannerEdit.serializer()) ?: return@post
        call.applyPlannerEdit(server, edit)
    }
}

private fun Route.plannerReadRoutes(server: CompanionServer) {
    get("/api/planner/calendar") {
        val clientId = server.admitPlannerDevice(call) ?: return@get
        val calendar = server.planner.calendar() ?: return@get call.respondNoCalendar()
        val from = call.dateParam("from") ?: LocalDate.now().minusDays(DEFAULT_RANGE_DAYS)
        val to = call.dateParam("to") ?: from.plusDays(DEFAULT_RANGE_DAYS * 2)
        val document = withContext(Dispatchers.IO) { calendar.document() }
        val reply = PlannerCalendarResponse(
            services = document.plannerServices(from.toString(), to.toString()),
            templates = document.templates.map { PlannerTemplate(it.id, it.name, it.kind, it.startTime) },
            sections = document.preferences.sections.map { PlannerSection(it.name, it.colorHex) },
            use24HourClock = document.preferences.use24HourClock,
            defaultStartTime = document.preferences.defaultStartTime,
            canEdit = server.permits(clientId, DevicePermission.PLAN_CALENDAR),
        )
        call.respondJson(PlannerCalendarResponse.serializer(), reply)
    }

    get("/api/planner/songs") {
        server.admitPlannerDevice(call) ?: return@get
        val query = call.request.queryParameters["q"].orEmpty()
        val songbook = call.request.queryParameters["songbook"].orEmpty()
        val reply = withContext(Dispatchers.Default) { plannerSongs(server._songs, query, songbook) }
        call.respondJson(PlannerSongsResponse.serializer(), reply)
    }

    get("/api/planner/song") {
        server.admitPlannerDevice(call) ?: return@get
        val songId = call.request.queryParameters["id"].orEmpty()
        val song = server._songs.firstOrNull { it.songId == songId }
            ?: return@get call.respondError(HttpStatusCode.NotFound, "song_not_found")
        call.respondJson(SongDetailDto.serializer(), buildSongDetail(song, repeatChorus = server.repeatChorus))
    }

    get("/api/planner/presets") {
        server.admitPlannerDevice(call) ?: return@get
        val calendar = server.planner.calendar() ?: return@get call.respondNoCalendar()
        val presets = withContext(Dispatchers.IO) { plannerPresets(calendar.presets()) }
        call.respondJson(ListSerializer(PlannerPreset.serializer()), presets)
    }

    plannerBibleRoutes(server)
}

private fun Route.plannerBibleRoutes(server: CompanionServer) {
    get("/api/planner/bibles") {
        server.admitPlannerDevice(call) ?: return@get
        val bibles = withContext(Dispatchers.IO) { server.planner.library.bibles() }
        call.respondJson(ListSerializer(PlannerBible.serializer()), bibles)
    }

    get("/api/planner/bible") {
        server.admitPlannerDevice(call) ?: return@get
        val params = call.request.queryParameters
        val id = params["bible"]?.toIntOrNull() ?: 0
        val book = params["book"]?.toIntOrNull()
        val chapter = params["chapter"]?.toIntOrNull()
        val library = server.planner.library
        if (book == null || chapter == null) {
            val books = withContext(Dispatchers.IO) { library.books(id) }
                ?: return@get call.respondError(HttpStatusCode.NotFound, "bible_not_found")
            call.respondJson(PlannerBibleBooksResponse.serializer(), books)
        } else {
            val verses = withContext(Dispatchers.IO) { library.chapter(id, book, chapter) }
                ?: return@get call.respondError(HttpStatusCode.NotFound, "chapter_not_found")
            call.respondJson(PlannerChapterResponse.serializer(), verses)
        }
    }
}

/** Asks the operator to let [clientId] in, once a run of the app; answers the browser either way. */
private suspend fun ApplicationCall.connectPlanner(server: CompanionServer, clientId: String) {
    val planner = server.planner
    if (planner.isAdmitted(clientId)) return respondJson(PlannerEditReply.serializer(), PlannerEditReply())
    val body = decodeBody(PlannerConnectBody.serializer()) ?: return
    if (planner.pending.size >= WebPlanner.MAX_PENDING_CONNECTS || !planner.pending.add(clientId)) {
        return respondError(HttpStatusCode.TooManyRequests, "connect_pending")
    }
    try {
        val pending = PendingPlannerConnect(clientId, Sanitize.cleanText(body.deviceName, MAX_DEVICE_NAME_CHARS))
        planner.onConnect.emit(pending)
        val allowed = withTimeoutOrNull(CONNECT_WAIT_MS) { pending.decision.await() } ?: false
        // Settled either way, so an Allow clicked after the browser gave up does nothing.
        pending.decision.complete(allowed)
        if (allowed) {
            planner.admit(clientId)
            respondJson(PlannerEditReply.serializer(), PlannerEditReply())
        } else {
            respondError(HttpStatusCode.Forbidden, "connection_denied")
        }
    } finally {
        planner.pending.remove(clientId)
    }
}

private suspend fun ApplicationCall.applyPlannerEdit(server: CompanionServer, edit: PlannerEdit) {
    val calendar = server.planner.calendar() ?: return respondNoCalendar()
    try {
        val serviceId = withContext(Dispatchers.IO) { calendar.apply(edit, server._songs) }
        respondJson(PlannerEditReply.serializer(), PlannerEditReply(serviceId = serviceId))
    } catch (_: PlannerEditFailure.Stale) {
        respondError(HttpStatusCode.Conflict, "stale")
    } catch (_: PlannerEditFailure.Missing) {
        respondError(HttpStatusCode.NotFound, "not_found")
    } catch (_: PlannerEditFailure.Invalid) {
        respondError(HttpStatusCode.BadRequest, "invalid")
    }
}

/** Whether the planner answers [call] at all; one refused is told the page is not there. */
private suspend fun CompanionServer.admitPlanner(call: ApplicationCall): Boolean {
    if (!planner.enabled || call.request.headers[TUNNEL_HEADER] != null) {
        call.respondText("Not found", status = HttpStatusCode.NotFound)
        return false
    }
    call.response.header(HttpHeaders.CacheControl, "no-store")
    call.response.header("X-Content-Type-Options", "nosniff")
    return true
}

/** The device behind [call] once it is admitted, keyed and let in; null when the call was answered. */
private suspend fun CompanionServer.admitPlannerDevice(call: ApplicationCall): String? {
    if (!admitPlanner(call) || !checkApiKey(call)) return null
    val clientId = call.plannerDeviceId() ?: return null
    if (isClientBlocked(clientId)) {
        planner.forget(clientId)
        call.respondError(HttpStatusCode.Forbidden, "blocked")
        return null
    }
    if (!planner.isAdmitted(clientId)) {
        call.respondError(HttpStatusCode.Unauthorized, "not_connected")
        return null
    }
    return clientId
}
