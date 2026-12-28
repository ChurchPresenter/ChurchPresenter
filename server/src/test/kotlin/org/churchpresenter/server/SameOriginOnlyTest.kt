package org.churchpresenter.server

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.header
import io.ktor.client.request.options
import io.ktor.client.request.post
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.websocket.Frame
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.churchpresenter.settings.utils.Constants
import org.junit.AfterClass
import org.junit.BeforeClass
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Which browser pages the server answers: its own, and nothing that names another host. */
class SameOriginOnlyTest {

    companion object {
        private lateinit var server: CompanionServer
        private lateinit var client: HttpClient
        private lateinit var base: String
        private val cleared = CopyOnWriteArrayList<Unit>()
        private val scope = CoroutineScope(Dispatchers.Default)
        private var realHome: String? = null

        @JvmStatic
        @BeforeClass
        fun startServer() {
            TestSingletons.latchToTestHome()
            realHome = System.getProperty("user.home")
            System.setProperty("user.home", Files.createTempDirectory("cp-same-origin-home").toString())
            server = CompanionServer(shutdownGraceMs = 0)
            server.start(port = testPort(39_870))
            val port = runBlocking {
                withTimeoutOrNull(10_000) {
                    while (!server.isRunning.value || server.serverUrl.value.isBlank()) {
                        kotlinx.coroutines.delay(25)
                    }
                    server.serverUrl.value.substringAfterLast(':').toInt()
                }
            } ?: error("server did not start")
            base = "127.0.0.1:$port"
            scope.launch { server.onClear.collect { cleared.add(Unit) } }
            client = HttpClient(CIO) { install(WebSockets) }
        }

        @JvmStatic
        @AfterClass
        fun stopServer() {
            scope.cancel()
            client.close()
            server.stop()
            realHome?.let { System.setProperty("user.home", it) }
        }
    }

    private fun clear(origin: String?): HttpResponse = runBlocking {
        client.post("http://$base/api/clear") { origin?.let { header(HttpHeaders.Origin, it) } }
    }

    private fun preflight(origin: String): HttpResponse = runBlocking {
        client.options("http://$base/api/clear") {
            header(HttpHeaders.Origin, origin)
            header(HttpHeaders.AccessControlRequestMethod, "POST")
        }
    }

    private fun openSocket(origin: String?) = runBlocking {
        client.webSocket(
            "ws://$base${Constants.ENDPOINT_WS}",
            request = { origin?.let { header(HttpHeaders.Origin, it) } },
        ) { assertIs<Frame.Text>(incoming.receive()) }
    }

    @Test
    fun `a client that sends no Origin is served`() {
        assertEquals(HttpStatusCode.OK, clear(origin = null).status)
        openSocket(origin = null)
    }

    @Test
    fun `the server's own pages are served, over http and through an https front`() {
        assertEquals(HttpStatusCode.OK, clear("http://$base").status)
        assertEquals(HttpStatusCode.OK, clear("https://$base").status)
        openSocket("http://$base")
    }

    @Test
    fun `another host's page is refused and nothing happens`() {
        clear(origin = null)
        runBlocking { withTimeoutOrNull(2_000) { while (cleared.isEmpty()) kotlinx.coroutines.delay(10) } }
        val before = cleared.size
        assertTrue(before > 0)
        listOf("http://example.com", "http://127.0.0.1:1", "null").forEach { origin ->
            val response = clear(origin)
            assertEquals(HttpStatusCode.Forbidden, response.status, origin)
            assertEquals(null, response.headers[HttpHeaders.AccessControlAllowOrigin])
        }
        runBlocking { kotlinx.coroutines.delay(200) }
        assertEquals(before, cleared.size)
    }

    @Test
    fun `another host's preflight and WebSocket are refused`() {
        assertEquals(HttpStatusCode.Forbidden, preflight("http://example.com").status)
        assertFails { openSocket("http://example.com") }
    }
}
