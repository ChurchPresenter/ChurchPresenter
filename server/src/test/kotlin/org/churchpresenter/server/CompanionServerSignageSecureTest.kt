package org.churchpresenter.server

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.churchpresenter.signage.core.Platform
import org.churchpresenter.signage.core.PlayerMessage
import org.churchpresenter.signage.core.ProofRequest
import org.churchpresenter.signage.core.ProofResponse
import org.churchpresenter.signage.core.ServerMessage
import org.churchpresenter.signage.core.SignageJson
import org.churchpresenter.signage.core.serverProof
import org.churchpresenter.signage.core.sha256Hex
import org.churchpresenter.signage.hub.PendingScreen
import org.churchpresenter.signage.hub.SignageHub
import java.nio.file.Files
import java.security.cert.X509Certificate
import javax.net.ssl.X509TrustManager
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The signage players' encrypted link on a running server: the proof, the new token, the plain port after it. */
class CompanionServerSignageSecureTest {
    private lateinit var server: CompanionServer
    private var port = 0
    private var securePort = 0
    private val dir = Files.createTempDirectory("cp-signage-secure")
    private val scope = CoroutineScope(Job())
    private val hub = SignageHub(dir, "Main PC", scope)
    private var certificate = ""

    /** Takes any certificate and remembers it, as a player does before asking for the proof. */
    private val trust = object : X509TrustManager {
        override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {
            certificate = sha256Hex(chain.first().encoded)
        }

        override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) = Unit

        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
    }
    private val client = HttpClient(CIO) {
        install(WebSockets)
        engine { https { trustManager = trust } }
    }

    @BeforeTest
    fun startServer() {
        runBlocking { hub.registry.load() }
        server = CompanionServer(shutdownGraceMs = 0)
        server.signageEnabled = true
        server.signage = hub
        server.start(port = testPort(39_990))
        runBlocking {
            withTimeoutOrNull(WAIT_MS) {
                while (server.serverUrl.value.isBlank() || server.signageLink.port == null) delay(POLL_MS)
            } ?: error("server did not start")
        }
        port = server.serverUrl.value.substringAfterLast(':').toInt()
        securePort = server.signageLink.port!!
    }

    @AfterTest
    fun stopServer() {
        runCatching { client.close() }
        runCatching { server.stop() }
        scope.cancel()
        dir.toFile().deleteRecursively()
    }

    private fun plain(path: String) = "http://127.0.0.1:$port/api/signage$path"

    private fun secure(path: String) = "https://127.0.0.1:$securePort/api/signage$path"

    private fun paired(): String = hub.registry.pair(
        PendingScreen("player-1", "4821", Platform.LINUX_X64, "26.0.8", 1920, 1080, "127.0.0.1"),
        "Lobby",
    )

    private suspend fun prove(playerId: String, nonce: String): List<String> {
        val asked = SignageJson.encodeToString(ProofRequest.serializer(), ProofRequest(playerId, nonce))
        val answer = client.post(secure("/prove")) { setBody(asked) }.bodyAsText()
        return SignageJson.decodeFromString(ProofResponse.serializer(), answer).proofs
    }

    /** Connects a paired player with [token] over the encrypted link and returns the first thing it hears. */
    private suspend fun connect(token: String): ServerMessage? {
        var heard: ServerMessage? = null
        client.webSocket(urlString = "wss://127.0.0.1:$securePort/api/signage/ws", request = { bearerAuth(token) }) {
            sayHello()
            heard = withTimeoutOrNull(QUIET_MS) {
                (incoming.receiveCatching().getOrNull() as? Frame.Text)
                    ?.let { SignageJson.decodeFromString(ServerMessage.serializer(), it.readText()) }
            }
        }
        return heard
    }

    private suspend fun DefaultClientWebSocketSession.sayHello() {
        val hello = PlayerMessage.Hello("player-1", "26.0.8", 1, 1, null, 1920, 1080, Platform.LINUX_X64)
        send(Frame.Text(SignageJson.encodeToString(PlayerMessage.serializer(), hello)))
    }

    @Test
    fun thePlainPortSaysWhereTheEncryptedOneIs() = runBlocking<Unit> {
        assertEquals("$securePort", client.get(plain("/secure-port")).bodyAsText())
    }

    @Test
    fun theProofFitsTheCertificateItIsSentOver() = runBlocking<Unit> {
        val token = paired()
        val proofs = prove("player-1", "abc")
        val expected = serverProof(sha256Hex(token.toByteArray()), "player-1", "abc", certificate)
        assertEquals(listOf(expected), proofs)
        assertEquals(emptyList(), prove("someone-else", "abc"))
    }

    @Test
    fun aScreenFromBeforeTheLinkGetsANewTokenAndIsRefusedOnThePlainPort() = runBlocking<Unit> {
        val old = paired()
        val first = assertIs<ServerMessage.NewToken>(connect(old)).token
        val again = assertIs<ServerMessage.NewToken>(connect(old), "the first was lost on the way").token
        assertEquals(2, prove("player-1", "abc").size)
        assertNull(connect(again))
        assertEquals(1, prove("player-1", "abc").size)
        assertNull(hub.registry.byToken(old))
        assertNull(hub.registry.byToken(first))
        assertEquals(403, client.get(plain("/instance")) { bearerAuth(again) }.status.value)
        assertEquals(200, client.get(secure("/instance")) { bearerAuth(again) }.status.value)
    }

    @Test
    fun aRemovedScreenCanStillBeShownItWasKnown() = runBlocking<Unit> {
        val token = paired()
        connect(token)
        hub.revoke("player-1")
        assertTrue(prove("player-1", "abc").isNotEmpty())
    }

    @Test
    fun turningSignageOffClosesTheLink() = runBlocking<Unit> {
        server.signageEnabled = false
        withTimeoutOrNull(WAIT_MS) {
            while (server.signageLink.port != null) delay(POLL_MS)
        } ?: error("still open")
    }

    private companion object {
        const val WAIT_MS = 5_000L
        const val QUIET_MS = 1_000L
        const val POLL_MS = 10L
    }
}
