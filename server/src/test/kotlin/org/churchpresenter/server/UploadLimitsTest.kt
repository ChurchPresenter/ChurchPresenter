package org.churchpresenter.server

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.utils.io.ByteWriteChannel
import io.ktor.utils.io.writeFully
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.churchpresenter.settings.utils.Constants
import org.junit.AfterClass
import org.junit.BeforeClass
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.Base64
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Upload limits hold against the bytes that arrive, not only against what the request declares. */
class UploadLimitsTest {

    companion object {
        private const val DEVICE = "approved-device"

        private const val INLINE_LIMIT = 1024 * 1024
        private lateinit var server: CompanionServer
        private lateinit var client: HttpClient
        private lateinit var base: String
        private lateinit var tempHome: File
        private var realHome: String? = null

        @JvmStatic
        @BeforeClass
        fun startServer() {
            TestSingletons.latchToTestHome()
            realHome = System.getProperty("user.home")
            tempHome = Files.createTempDirectory("cp-upload-limits-home").toFile()
            System.setProperty("user.home", tempHome.absolutePath)
            server = CompanionServer(shutdownGraceMs = 0)
            server.start(port = testPort(39_880))
            base = runBlocking {
                withTimeoutOrNull(10_000) {
                    while (!server.isRunning.value || server.serverUrl.value.isBlank()) {
                        kotlinx.coroutines.delay(25)
                    }
                    "http://127.0.0.1:" + server.serverUrl.value.substringAfterLast(':')
                }
            } ?: error("server did not start")
            client = HttpClient(CIO)
        }

        @JvmStatic
        @AfterClass
        fun stopServer() {
            client.close()
            server.stop()
            maxInlineUploadBytes = MAX_INLINE_UPLOAD_BYTES
            realHome?.let { System.setProperty("user.home", it) }
            tempHome.deleteRecursively()
        }
    }

    @BeforeTest
    fun allowUploads() {
        server.updateFileUploadEnabled(true)
        server.updateMaxMediaUploadMb(1)
        maxInlineUploadBytes = INLINE_LIMIT
        File(tempHome, ".churchpresenter").deleteRecursively()
    }

    /** A body sent in chunks, with no `Content-Length`. */
    private class Unsized(private val bytes: ByteArray) : OutgoingContent.WriteChannelContent() {
        override val contentType = ContentType.Application.Json
        override suspend fun writeTo(channel: ByteWriteChannel) = channel.writeFully(bytes)
    }

    private fun send(path: String, bytes: ByteArray): HttpResponse = runBlocking {
        client.post("$base$path") {
            header(Constants.HEADER_DEVICE_ID, DEVICE)
            setBody(Unsized(bytes))
        }
    }

    private fun inlineUpload(name: String, size: Int): ByteArray {
        val data = Base64.getEncoder().encodeToString(ByteArray(size))
        return """{"name":"$name","data":"data:application/octet-stream;base64,$data"}""".toByteArray()
    }

    private fun savedFiles(): List<File> =
        File(tempHome, ".churchpresenter").walkTopDown().filter { it.isFile }.toList()

    private fun assertRefused(path: String, bytes: ByteArray) {
        val response = send(path, bytes)
        assertEquals(HttpStatusCode.PayloadTooLarge, response.status, path)
        assertTrue(runBlocking { response.bodyAsText() }.contains("too large"))
        assertEquals(emptyList(), savedFiles(), path)
    }

    @Test
    fun `an over-long deck or picture that declares no length is refused and not saved`() {
        val tooBig = INLINE_LIMIT
        assertRefused("${Constants.ENDPOINT_PRESENTATIONS}/upload", inlineUpload("deck.pdf", tooBig))
        assertRefused("${Constants.ENDPOINT_PICTURES}/upload", inlineUpload("photo.jpg", tooBig))
        server.presentationRemoteEnabled = true
        server.presentationRemoteDevices.add(DEVICE)
        assertRefused("/api/presentation-remote/upload", inlineUpload("deck.pdf", tooBig))
    }

    @Test
    fun `over-long media that declares no length is refused and its part is removed`() {
        assertRefused("${Constants.ENDPOINT_MEDIA_UPLOAD}?name=clip.mp4", ByteArray(3 * 1024 * 1024))
    }

    @Test
    fun `uploads within the limit are saved whole without a declared length`() {
        val media = ByteArray(1024 * 1024) { it.toByte() }
        assertEquals(HttpStatusCode.OK, send("${Constants.ENDPOINT_MEDIA_UPLOAD}?name=clip.mp4", media).status)
        assertContentEquals(media, savedFiles().single().readBytes())
        val picture = inlineUpload("photo.jpg", 1000)
        assertEquals(HttpStatusCode.OK, send("${Constants.ENDPOINT_PICTURES}/upload", picture).status)
    }

    @Test
    fun `copying stops at the limit`() {
        val exact = ByteArrayOutputStream()
        assertEquals(5L, "12345".byteInputStream().copyWithin(exact, 5))
        assertEquals("12345", exact.toString())
        val over = ByteArrayOutputStream()
        assertNull("123456".byteInputStream().copyWithin(over, 5))
        assertTrue(over.size() <= 5)
    }
}
