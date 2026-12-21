package org.churchpresenter.server

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.churchpresenter.calendar.CalendarStore
import org.churchpresenter.calendar.PresetStore
import org.churchpresenter.calendar.model.CalendarDocument
import org.churchpresenter.calendar.model.PlannedService
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.settings.utils.Constants
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The web planner over HTTP: who gets in, what it reads, and an edit landing in `calendar.json`. */
class PlannerRoutesTest {

    private val server = CompanionServer(shutdownGraceMs = 0)
    private val client = HttpClient(CIO)
    private val folder: File = createTempDirectory("planner-calendar").toFile()
    private val bibles: File = createTempDirectory("planner-bibles").toFile()
    private var base = ""

    private val device = "web-" + "a".repeat(40)

    @BeforeTest
    fun startServer() {
        CalendarStore(folder).save(
            CalendarDocument(
                services = listOf(
                    PlannedService(
                        id = "svc",
                        date = "2026-09-20",
                        name = "Sunday",
                        startTime = "10:00",
                        items = listOf(ScheduleItem.SongItem("row", 5, "Amazing Grace", "Hymns", songId = "Hymns::5")),
                        updatedAt = "2026-09-01T00:00:00Z",
                    ),
                ),
            ),
        )
        val pictures = ScheduleItem.PictureItem("p", "/pics/Welcome", folderName = "Welcome", imageCount = 3)
        PresetStore(folder).add("Welcome loop", pictures)
        File(bibles, "sample.spb").writeText(
            "##Title: Sample Bible\n1 Genesis 1\n-----\n" +
                "B001C001V001 1 1 1 In the beginning God created the heavens and the earth.\n" +
                "B001C001V002 1 1 2 Now the earth was formless and void.\n",
        )
        server.planner.calendarFolder = folder
        server.planner.bibleFolder = bibles.absolutePath
        server.planner.strings = mapOf("planner_title" to "Web Planner")
        server.updateSongs(
            listOf(SongItem("5", "Amazing Grace", "Hymns", lyrics = listOf("Amazing grace, how sweet"))),
        )
        server.start(port = testPort(39_765))
        val url = runBlocking { withTimeout(10_000) { server.serverUrl.first { it.isNotBlank() } } }
        base = "http://127.0.0.1:${url.substringAfterLast(':')}"
    }

    @AfterTest
    fun stopServer() {
        client.close()
        server.stop()
        folder.deleteRecursively()
        bibles.deleteRecursively()
    }

    private suspend fun get(path: String, id: String = device): HttpResponse =
        client.get("$base$path") { header(Constants.HEADER_DEVICE_ID, id) }

    private suspend fun post(path: String, body: String, origin: String? = null): HttpResponse =
        client.post("$base$path") {
            header(Constants.HEADER_DEVICE_ID, device)
            origin?.let { header("Origin", it) }
            contentType(ContentType.Application.Json)
            setBody(body)
        }

    private suspend fun edit(body: String): HttpResponse = post("/api/planner/edit", body)

    /** Connects [device], the operator answering [allow]. */
    private suspend fun connect(allow: Boolean = true): HttpResponse = coroutineScope {
        val answer = launch { server.planner.onConnect.first().decision.complete(allow) }
        post("/api/planner/connect", """{"deviceName":"Office PC"}""").also { answer.join() }
    }

    @Test
    fun `switched off, or through the tunnel, nothing is there`() = runBlocking {
        assertEquals(HttpStatusCode.NotFound, client.get("$base/planner").status)

        server.planner.enabled = true
        val tunnelled = client.get("$base/planner") { header("CF-Connecting-IP", "203.0.113.7") }

        assertEquals(HttpStatusCode.NotFound, tunnelled.status)
    }

    @Test
    fun `the page and its words are served before connecting, locked down`() = runBlocking {
        server.planner.enabled = true

        val page = client.get("$base/planner")

        assertEquals(HttpStatusCode.OK, page.status)
        assertTrue("<html" in page.bodyAsText())
        assertTrue("default-src 'none'" in page.headers["Content-Security-Policy"].orEmpty())
        assertTrue("Web Planner" in client.get("$base/api/planner/strings").bodyAsText())
    }

    @Test
    fun `nothing is read until the device connects, and a short id is refused`() = runBlocking {
        server.planner.enabled = true

        assertEquals(HttpStatusCode.Unauthorized, get("/api/planner/calendar").status)
        assertEquals(HttpStatusCode.BadRequest, get("/api/planner/calendar", id = "short").status)
    }

    @Test
    fun `the operator refusing keeps the device out, allowing lets it in once`() = runBlocking {
        server.planner.enabled = true

        assertEquals(HttpStatusCode.Forbidden, connect(allow = false).status)
        assertEquals(HttpStatusCode.OK, connect(allow = true).status)
        assertEquals(HttpStatusCode.OK, post("/api/planner/connect", """{"deviceName":"Office PC"}""").status)
        assertEquals(HttpStatusCode.OK, get("/api/planner/calendar?from=2026-09-01&to=2026-09-30").status)
    }

    @Test
    fun `a connected device reads the calendar, the songs, the presets and the Bibles`() = runBlocking {
        server.planner.enabled = true
        connect()

        val calendar = get("/api/planner/calendar?from=2026-09-01&to=2026-09-30").bodyAsText()
        assertTrue("Amazing Grace" in calendar && "\"canEdit\":true" in calendar, calendar)

        assertTrue("Hymns::5" in get("/api/planner/songs?q=grace").bodyAsText())
        assertTrue("how sweet" in get("/api/planner/song?id=Hymns::5").bodyAsText())
        assertEquals(HttpStatusCode.NotFound, get("/api/planner/song?id=nope").status)

        val presets = get("/api/planner/presets").bodyAsText()
        assertTrue("Welcome loop" in presets && "/pics" !in presets, presets)

        assertTrue("sample" in get("/api/planner/bibles").bodyAsText())
        assertTrue("Genesis" in get("/api/planner/bible?bible=0").bodyAsText())
        assertTrue("formless" in get("/api/planner/bible?bible=0&book=1&chapter=1").bodyAsText())
        assertEquals(HttpStatusCode.NotFound, get("/api/planner/bible?bible=0&book=1&chapter=9").status)
        assertEquals(HttpStatusCode.NotFound, get("/api/planner/bible?bible=7").status)
    }

    @Test
    fun `an edit lands in the calendar file, and a stale one is refused`() = runBlocking {
        server.planner.enabled = true
        connect()
        val add = """{"type":"addRows","serviceId":"svc","expect":"2026-09-01T00:00:00Z",
            "rows":[{"type":"ministry","id":"new-row","title":"Prayer"}]}"""

        assertEquals(HttpStatusCode.OK, post("/api/planner/edit", add).status)

        val stored = CalendarStore(folder).load().document.serviceById("svc")!!
        assertEquals(listOf("row", "new-row"), stored.items.map { it.id })
        assertTrue(stored.updatedAt > "2026-09-01T00:00:00Z")
        assertEquals(HttpStatusCode.Conflict, post("/api/planner/edit", add).status)
    }

    @Test
    fun `an edit is refused for a bad body, a missing service, another site or no permission`() = runBlocking {
        server.planner.enabled = true
        connect()

        assertEquals(HttpStatusCode.BadRequest, post("/api/planner/edit", "{not json").status)
        assertEquals(HttpStatusCode.NotFound, edit("""{"type":"removeRow","serviceId":"gone","rowId":"x"}""").status)
        assertEquals(
            HttpStatusCode.BadRequest,
            edit(
                """{"type":"addService","date":"x","name":"A",
            "startTime":"10:00"}""",
            ).status,
        )
        assertEquals(
            HttpStatusCode.Forbidden,
            post("/api/planner/edit", DISARM, origin = "http://evil.example").status,
        )

        server.devicePermissions = mapOf(device to DevicePermissions().with(DevicePermission.PLAN_CALENDAR, false))
        assertEquals(HttpStatusCode.Forbidden, edit(DISARM).status)
        assertTrue("\"canEdit\":false" in get("/api/planner/calendar").bodyAsText())
    }

    @Test
    fun `a new service answers with its id, and a blocked or forgotten device is let in no longer`() = runBlocking {
        server.planner.enabled = true
        connect()

        val made = edit("""{"type":"addService","date":"2026-10-04","name":"Evening","startTime":"18:00"}""")
        assertTrue("serviceId" in made.bodyAsText())

        server.planner.forget(device)
        assertEquals(HttpStatusCode.Unauthorized, get("/api/planner/calendar").status)

        connect()
        server.blockedClientIds = setOf(device)
        assertEquals(HttpStatusCode.Forbidden, get("/api/planner/calendar").status)
        server.blockedClientIds = emptySet()
        assertEquals(HttpStatusCode.Unauthorized, get("/api/planner/presets").status, "blocking forgot the connection")
    }

    @Test
    fun `without a calendar folder the planner says so`() = runBlocking {
        server.planner.enabled = true
        server.planner.calendarFolder = null
        connect()

        assertEquals(HttpStatusCode.ServiceUnavailable, get("/api/planner/calendar").status)
        assertEquals(HttpStatusCode.ServiceUnavailable, get("/api/planner/presets").status)
        assertEquals(HttpStatusCode.ServiceUnavailable, edit(DISARM).status)
    }

    @Test
    fun `the API key is asked for when it is on`() = runBlocking {
        server.planner.enabled = true
        server.updateApiKey(enabled = true, key = "secret")

        assertEquals(HttpStatusCode.Unauthorized, post("/api/planner/connect", """{"deviceName":"PC"}""").status)
        val keyed = client.get("$base/api/planner/calendar") {
            header(Constants.HEADER_DEVICE_ID, device)
            header(Constants.HEADER_API_KEY, "secret")
        }
        assertEquals(HttpStatusCode.Unauthorized, keyed.status, "keyed, but not yet connected")
        assertTrue("not_connected" in keyed.bodyAsText())
    }

    @Test
    fun `one prompt at a time per device, and a bad connect body or id is refused`() = runBlocking {
        server.planner.enabled = true
        coroutineScope {
            val first = launch { post("/api/planner/connect", """{"deviceName":"PC"}""") }
            val pending = server.planner.onConnect.first()

            assertEquals(HttpStatusCode.TooManyRequests, post("/api/planner/connect", """{"deviceName":"PC"}""").status)

            pending.decision.complete(true)
            first.join()
        }
        server.planner.forget(device)
        assertEquals(HttpStatusCode.BadRequest, post("/api/planner/connect", "[]").status)
        val noId = client.post("$base/api/planner/connect") { setBody("{}") }
        assertEquals(HttpStatusCode.BadRequest, noId.status)
    }

    @Test
    fun `a write from the planner's own page is let through`() = runBlocking {
        server.planner.enabled = true
        connect()

        assertEquals(HttpStatusCode.OK, post("/api/planner/edit", DISARM, origin = base).status)
        assertEquals(false, CalendarStore(folder).load().document.serviceById("svc")?.armed)
    }

    @Test
    fun `the calendar defaults to the weeks around today, and a bad date falls back`() = runBlocking {
        server.planner.enabled = true
        connect()

        assertEquals(HttpStatusCode.OK, get("/api/planner/calendar?from=soon&to=later").status)
        assertTrue("\"services\":[]" in get("/api/planner/calendar?from=2030-01-01").bodyAsText())
        assertTrue("Hymns::5" in get("/api/planner/songs?songbook=Hymns").bodyAsText())
        assertTrue("Hymns::5" !in get("/api/planner/songs?songbook=Praise").bodyAsText())
    }

    @Test
    fun `with no Bible folder there are no translations to read`() = runBlocking {
        server.planner.enabled = true
        server.planner.bibleFolder = ""
        connect()

        assertEquals("[]", get("/api/planner/bibles").bodyAsText())
        assertEquals(HttpStatusCode.NotFound, get("/api/planner/bible?bible=0&book=1&chapter=1").status)
    }

    @Test
    fun `switched off, no planner route answers, keyed or not`() = runBlocking {
        val paths = listOf("calendar", "songs", "song?id=x", "presets", "bibles", "bible", "strings")
        paths.forEach { assertEquals(HttpStatusCode.NotFound, get("/api/planner/$it").status, it) }
        assertEquals(HttpStatusCode.NotFound, post("/api/planner/connect", "{}").status)
        assertEquals(HttpStatusCode.NotFound, edit(DISARM).status)
    }

    @Test
    fun `a device id with characters an id never has is refused, and so is a connect from another site`() =
        runBlocking {
            server.planner.enabled = true

            assertEquals(HttpStatusCode.BadRequest, get("/api/planner/calendar", id = "x".repeat(33) + " !").status)
            val foreign = post("/api/planner/connect", """{"deviceName":"PC"}""", origin = "http://evil.example")
            assertEquals(HttpStatusCode.Forbidden, foreign.status)
        }

    @Test
    fun `an edit that changes nothing writes nothing, and a stale check on a gone service says so`() = runBlocking {
        server.planner.enabled = true
        connect()
        val file = File(folder, "calendar.json")
        val before = file.readText()

        assertEquals(HttpStatusCode.OK, edit("""{"type":"addSection","name":"Prayer Time","color":"#111111"}""").status)
        val stamped = file.readText()
        assertEquals(HttpStatusCode.OK, edit("""{"type":"addSection","name":"prayer time","color":"#222222"}""").status)

        assertTrue(before != stamped)
        assertEquals(stamped, file.readText(), "adding a section that is there already wrote the file again")
        assertEquals(
            HttpStatusCode.NotFound,
            edit(
                """{"type":"setArmed","serviceId":"gone",
            "armed":true,"expect":"x"}""",
            ).status,
        )
    }

    private companion object {
        const val DISARM = """{"type":"setArmed","serviceId":"svc","armed":false}"""
    }
}
