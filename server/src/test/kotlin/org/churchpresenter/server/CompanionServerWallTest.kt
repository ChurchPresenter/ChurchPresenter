package org.churchpresenter.server

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.churchpresenter.settings.WallCommand
import org.churchpresenter.settings.utils.Constants
import org.junit.AfterClass
import org.junit.BeforeClass
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Driving a video wall from a remote client: `POST /api/wall`. Dev mode only. */
class CompanionServerWallTest {

    private lateinit var client: HttpClient
    private var collector: CoroutineScope? = null

    companion object {
        private lateinit var server: CompanionServer
        private var port: Int = 0

        @JvmStatic
        @BeforeClass
        fun startServer() {
            server = CompanionServer(shutdownGraceMs = 0)
            server.start(port = testPort(39_960))
            port = runBlocking {
                withTimeoutOrNull(10_000) {
                    while (!server.isRunning.value || server.serverUrl.value.isBlank()) {
                        kotlinx.coroutines.delay(25)
                    }
                    server.serverUrl.value.substringAfterLast(':').toInt()
                }
            } ?: error("server did not start")
        }

        @JvmStatic
        @AfterClass
        fun stopServer() {
            runCatching { server.stop() }
        }
    }

    @BeforeTest
    fun reset() {
        server.devMode = true
        server.updateApiKey(enabled = false, key = "")
        client = HttpClient(CIO)
    }

    @AfterTest
    fun close() {
        runCatching { collector?.cancel() }
        collector = null
        runCatching { client.close() }
    }

    private fun post(body: String, apiKey: String? = null): HttpResponse = runBlocking {
        client.post("http://127.0.0.1:$port${Constants.ENDPOINT_WALL}") {
            apiKey?.let { header(Constants.HEADER_API_KEY, it) }
            setBody(body)
        }
    }

    private fun nextCommand(): CompletableDeferred<WallCommand> {
        val next = CompletableDeferred<WallCommand>()
        val scope = CoroutineScope(Dispatchers.IO).also { collector = it }
        scope.launch { server.onWall.collect { next.complete(it) } }
        runBlocking { withTimeoutOrNull(5_000) { server.onWall.subscriptionCount.first { it > 0 } } }
        return next
    }

    @Test
    fun `a command reaches the app as sent`() {
        val next = nextCommand()
        val response = post("""{"testPattern":"GRID","arrangement":"Concert","tile":2,"blank":true}""")
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(WallCommand("GRID", "Concert", 2, true), runBlocking { withTimeoutOrNull(2_000) { next.await() } })
    }

    @Test
    fun `a body that is not JSON is refused`() {
        assertEquals(HttpStatusCode.BadRequest, post("not json").status)
    }

    @Test
    fun `outside dev mode it is refused`() {
        server.devMode = false
        assertEquals(HttpStatusCode.Forbidden, post("""{"testPattern":"GRID"}""").status)
    }

    @Test
    fun `the API key is asked for`() {
        server.updateApiKey(enabled = true, key = "secret")
        assertEquals(HttpStatusCode.Unauthorized, post("""{"testPattern":"OFF"}""").status)
        assertEquals(HttpStatusCode.OK, post("""{"testPattern":"OFF"}""", apiKey = "secret").status)
    }
}
