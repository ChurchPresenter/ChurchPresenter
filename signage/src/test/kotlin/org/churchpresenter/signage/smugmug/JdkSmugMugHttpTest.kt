package org.churchpresenter.signage.smugmug

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException
import java.io.UncheckedIOException
import java.net.Authenticator
import java.net.CookieHandler
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ProxySelector
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Path
import java.time.Duration
import java.util.Optional
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLParameters
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.io.path.exists
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.readText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The JDK client against a local server: replies read, busy answers tried again, files saved whole. */
@OptIn(ExperimentalPathApi::class)
class JdkSmugMugHttpTest {
    private val root: Path = createTempDirectory("smugmug-http")
    private val busyLeft = AtomicInteger(0)
    private val pauses = mutableListOf<Long>()
    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).apply {
        createContext("/") { exchange ->
            val (status, body) = when (exchange.requestURI.path) {
                "/json" -> if (busyLeft.getAndDecrement() > 0) 429 to "" else 200 to """{"Response":{"Name":"ok"}}"""
                "/text" -> 200 to "<html>not json</html>"
                "/photo.jpg" -> 200 to "photo bytes"
                else -> 404 to "{}"
            }
            val bytes = body.toByteArray()
            exchange.sendResponseHeaders(status, if (bytes.isEmpty()) -1 else bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        start()
    }
    private val base = "http://127.0.0.1:${server.address.port}"
    private val http = JdkSmugMugHttp(pause = { pauses += it })

    @AfterTest
    fun cleanUp() {
        server.stop(0)
        root.deleteRecursively()
    }

    @Test
    fun `a reply is read, after busy answers are waited out`() = runTest {
        busyLeft.set(2)
        val reply = http.json("$base/json")
        assertEquals(listOf(2_000L, 4_000L), pauses)
        assertEquals("ok", (reply["Response"] as JsonObject)["Name"]!!.jsonPrimitive.content)
    }

    @Test
    fun `a server that stays busy, a missing page and a page that is not JSON fail`() = runTest {
        busyLeft.set(10)
        assertEquals(429, assertFailsWith<SmugMugStatusException> { http.json("$base/json") }.status)
        assertEquals(404, assertFailsWith<SmugMugStatusException> { http.json("$base/missing") }.status)
        assertFailsWith<IOException> { http.json("$base/text") }
    }

    @Test
    fun `a file is saved whole, and a failed one leaves nothing`() = runTest {
        val photo = root.resolve("photo.jpg")
        http.download("$base/photo.jpg", photo)
        assertEquals("photo bytes", photo.readText())
        val missing = root.resolve("missing.jpg")
        assertFailsWith<SmugMugStatusException> { http.download("$base/missing.jpg", missing) }
        assertFalse(missing.exists())
        assertTrue(root.listDirectoryEntries().none { it.fileName.toString().endsWith(".part") })
    }

    @Test
    fun `a computer that refuses the client its local socket fails as a dropped line does`() = runTest {
        val refused = JdkSmugMugHttp(client = RefusedClient())
        assertFailsWith<IOException> { refused.json("$base/json") }
    }

    /** A client on a computer that will not open the local socket it needs. */
    private class RefusedClient : HttpClient() {
        private fun refuse(): Nothing =
            throw UncheckedIOException(IOException("Unable to establish loopback connection"))

        override fun <T> send(request: HttpRequest, handler: HttpResponse.BodyHandler<T>): HttpResponse<T> = refuse()

        override fun <T> sendAsync(
            request: HttpRequest,
            handler: HttpResponse.BodyHandler<T>,
        ): CompletableFuture<HttpResponse<T>> = refuse()

        override fun <T> sendAsync(
            request: HttpRequest,
            handler: HttpResponse.BodyHandler<T>,
            push: HttpResponse.PushPromiseHandler<T>,
        ): CompletableFuture<HttpResponse<T>> = refuse()

        override fun cookieHandler(): Optional<CookieHandler> = Optional.empty()
        override fun connectTimeout(): Optional<Duration> = Optional.empty()
        override fun followRedirects(): Redirect = Redirect.NORMAL
        override fun proxy(): Optional<ProxySelector> = Optional.empty()
        override fun sslContext(): SSLContext = SSLContext.getDefault()
        override fun sslParameters(): SSLParameters = SSLParameters()
        override fun authenticator(): Optional<Authenticator> = Optional.empty()
        override fun version(): Version = Version.HTTP_2
        override fun executor(): Optional<Executor> = Optional.empty()
    }
}
