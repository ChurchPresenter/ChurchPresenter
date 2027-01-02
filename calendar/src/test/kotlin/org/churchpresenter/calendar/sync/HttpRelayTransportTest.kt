package org.churchpresenter.calendar.sync

import java.io.IOException
import java.io.UncheckedIOException
import java.net.Authenticator
import java.net.CookieHandler
import java.net.ProxySelector
import java.net.http.HttpClient
import java.net.http.HttpHeaders
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.Optional
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executor
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLParameters
import javax.net.ssl.SSLSession
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** The JDK transport sends what it is given, with or without a body, and reads the reply's status and ids. */
class HttpRelayTransportTest {

    /** Answers every request with [status], `ETag` and `cf-ray`, and keeps the requests it saw. */
    private class StandIn(private val status: Int, private val refusal: RuntimeException? = null) : HttpClient() {
        val sent = mutableListOf<HttpRequest>()

        @Suppress("UNCHECKED_CAST")
        override fun <T> send(request: HttpRequest, handler: HttpResponse.BodyHandler<T>): HttpResponse<T> {
            refusal?.let { throw it }
            sent += request
            return Reply(request, status, "ok") as HttpResponse<T>
        }

        override fun <T> sendAsync(request: HttpRequest, handler: HttpResponse.BodyHandler<T>) =
            CompletableFuture.completedFuture(send(request, handler))

        override fun <T> sendAsync(
            request: HttpRequest,
            handler: HttpResponse.BodyHandler<T>,
            push: HttpResponse.PushPromiseHandler<T>,
        ) = sendAsync(request, handler)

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

    private class Reply(private val request: HttpRequest, private val status: Int, private val body: String) :
        HttpResponse<String> {
        override fun statusCode() = status
        override fun request() = request
        override fun previousResponse(): Optional<HttpResponse<String>> = Optional.empty()
        override fun headers(): HttpHeaders =
            HttpHeaders.of(mapOf("ETag" to listOf("\"v1\""), "cf-ray" to listOf("ray-1"))) { _, _ -> true }
        override fun body() = body
        override fun sslSession(): Optional<SSLSession> = Optional.empty()
        override fun uri() = request.uri()
        override fun version(): HttpClient.Version = HttpClient.Version.HTTP_2
    }

    @Test
    fun `a call with a body and one without both go out, and the reply comes back whole`() {
        val client = StandIn(status = 201)
        val transport = HttpRelayTransport(client = client)

        val posted = transport.send("POST", "https://relay.example/i/abc", mapOf("Authorization" to "Bearer t"), "{}")
        val fetched = transport.send("GET", "https://relay.example/health", emptyMap(), null)

        assertEquals(listOf("POST", "GET"), client.sent.map { it.method() })
        assertEquals(2L, client.sent[0].bodyPublisher().get().contentLength())
        assertEquals(0L, client.sent[1].bodyPublisher().get().contentLength())
        assertEquals("Bearer t", client.sent[0].headers().firstValue("Authorization").orElse(""))
        listOf(posted, fetched).forEach {
            assertEquals(201, it.status)
            assertEquals("ok", it.body)
            assertEquals("\"v1\"", it.etag)
            assertEquals("ray-1", it.ray)
        }
    }

    @Test
    fun `a computer that refuses the client its local socket reads as a relay out of reach`() {
        val refused = UncheckedIOException(IOException("Unable to establish loopback connection"))
        val transport = HttpRelayTransport(client = StandIn(status = 200, refusal = refused))

        assertFailsWith<IOException> { transport.send("GET", "https://relay.example/health", emptyMap(), null) }
        assertFailsWith<RelayFailure.Unreachable> {
            RelayClient("https://relay.example", "inst", "i", transport).register()
        }
    }
}
