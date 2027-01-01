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
import org.churchpresenter.core.models.bible.SelectedVerse
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BibleXmlRoutesTest {

    private val server = CompanionServer(shutdownGraceMs = 0)
    private val client = HttpClient(CIO)
    private var address = ""

    @BeforeTest
    fun startServer() {
        server.start(port = testPort(39_743))
        val url = runBlocking { withTimeout(10_000) { server.serverUrl.first { it.isNotBlank() } } }
        address = "http://127.0.0.1:${url.substringAfterLast(':')}/api/live/bible.xml"
    }

    @AfterTest
    fun stopServer() {
        client.close()
        server.stop()
    }

    @Test
    fun `switched off, the address is not there`() = runBlocking {
        assertEquals(HttpStatusCode.NotFound, client.get(address).status)
    }

    @Test
    fun `switched on, the verse is served as UTF-8 XML, without a key and never cached`() = runBlocking {
        server.bibleXmlEnabled = true
        server.updateApiKey(enabled = true, key = "secret")
        server.liveBibleTexts = listOf(
            LiveBibleText(SelectedVerse(bookName = "Иоанна", chapter = 3, verseNumber = 16, verseText = "Ибо так")),
        )

        val response = client.get(address)
        val body = response.bodyAsText()

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("application/xml; charset=utf-8", response.headers["Content-Type"]?.lowercase())
        assertEquals("no-store", response.headers["Cache-Control"])
        assertTrue("<Reference>Иоанна 3:16</Reference>" in body, body)
    }

    @Test
    fun `a request that came through the tunnel is refused`() = runBlocking {
        server.bibleXmlEnabled = true

        val response = client.get(address) { header("CF-Connecting-IP", "203.0.113.7") }

        assertEquals(HttpStatusCode.NotFound, response.status)
    }
}
