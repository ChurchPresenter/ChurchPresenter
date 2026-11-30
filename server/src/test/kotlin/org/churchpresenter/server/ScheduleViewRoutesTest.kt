package org.churchpresenter.server

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.churchpresenter.core.models.schedule.ScheduleItem
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The read-only schedule page: off by default, local only, and never through the tunnel. */
class ScheduleViewRoutesTest {

    private val server = CompanionServer(shutdownGraceMs = 0)
    private val client = HttpClient(CIO)
    private var base = ""

    @BeforeTest
    fun startServer() {
        server.start(port = testPort(39_742))
        val url = runBlocking { withTimeout(10_000) { server.serverUrl.first { it.isNotBlank() } } }
        base = "http://127.0.0.1:${url.substringAfterLast(':')}"
    }

    @AfterTest
    fun stopServer() {
        client.close()
        server.stop()
    }

    @Test
    fun `switched off, neither the page nor its data is there`() = runBlocking {
        assertEquals(HttpStatusCode.NotFound, client.get("$base/schedule/view").status)
        assertEquals(HttpStatusCode.NotFound, client.get("$base/schedule/view/data").status)
    }

    @Test
    fun `switched on, the page is served without a key and locked down`() = runBlocking {
        server.scheduleViewEnabled = true

        val page = client.get("$base/schedule/view")

        assertEquals(HttpStatusCode.OK, page.status)
        assertTrue("<html" in page.bodyAsText())
        assertEquals("no-store", page.headers["Cache-Control"])
        assertEquals("nosniff", page.headers["X-Content-Type-Options"])
        assertTrue("default-src 'none'" in page.headers["Content-Security-Policy"].orEmpty())
    }

    @Test
    fun `the data is the schedule as last published`() = runBlocking {
        server.scheduleViewEnabled = true
        val song = ScheduleItem.SongItem("s", 12, "Amazing Grace", "Hymnal")
        server.updateScheduleView(listOf(ScheduleViewEntry(song, "10:05", false, ScheduleViewState.DONE)))

        val data = client.get("$base/schedule/view/data").bodyAsText()

        assertTrue("12 - Amazing Grace" in data, data)
        assertTrue("\"done\"" in data, data)
    }

    @Test
    fun `a request that came through the tunnel is refused`() = runBlocking {
        server.scheduleViewEnabled = true

        listOf("/schedule/view", "/schedule/view/data").forEach { path ->
            val response = client.get("$base$path") { header("CF-Connecting-IP", "203.0.113.7") }
            assertEquals(HttpStatusCode.NotFound, response.status, path)
        }
    }

    @Test
    fun `a stopped server shows no host`() = runBlocking {
        val stopped = CompanionServer(shutdownGraceMs = 0)

        stopped.updateDisplayHost("studio-pc").join()

        assertEquals("", stopped.serverUrl.value)
    }

    @Test
    fun `the shown host can be changed on a running server and put back`() = runBlocking {
        val automatic = server.serverUrl.value

        server.updateDisplayHost(" studio-pc ").join()
        assertTrue(server.serverUrl.value.startsWith("http://studio-pc:"), server.serverUrl.value)

        server.updateDisplayHost("").join()
        assertEquals(automatic.substringAfterLast(':'), server.serverUrl.value.substringAfterLast(':'))
        assertTrue("studio-pc" !in server.serverUrl.value)
    }
}
