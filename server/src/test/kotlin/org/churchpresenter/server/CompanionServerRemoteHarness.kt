package org.churchpresenter.server

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.churchpresenter.bible.SpbFixture
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.settings.utils.Constants
import org.junit.AfterClass
import org.junit.BeforeClass
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest

/** A started server, a phone to call it with and somebody to play the operator. */
abstract class CompanionServerRemoteHarness {

    internal lateinit var client: HttpClient
    internal var operatorScope: CoroutineScope? = null

    internal val json = Json { ignoreUnknownKeys = true }

    companion object {
        internal lateinit var server: CompanionServer
        internal var port: Int = 0

        @JvmStatic
        @BeforeClass
        fun startServer() {
            server = CompanionServer(shutdownGraceMs = 0)
            server.start(port = testPort(39_640))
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
    fun resetState() {
        // These are dev mode only features (AGENT.md); off, they refuse -- see the dev mode test.
        server.devMode = true
        client = HttpClient(CIO) { install(WebSockets) }
        server.updateApiKey(enabled = false, key = "")
        server.presentationRemoteEnabled = false
        server.presentationRemotePassword = ""
        server.clearPresentationState()
        server.updateSongs(emptyList())
        server.updateSchedule(emptyList())
        server.blockedClientIds = emptySet()
    }

    @AfterTest
    fun closeClient() {
        runCatching { operatorScope?.cancel() }
        operatorScope = null
        runCatching { client.close() }
    }

    // ── Driving the server ──────────────────────────────────────────────────────

    internal fun url(path: String) = "http://127.0.0.1:$port$path"

    internal fun get(path: String, apiKey: String? = null): HttpResponse = runBlocking {
        client.get(url(path)) { apiKey?.let { header(Constants.HEADER_API_KEY, it) } }
    }

    internal fun post(path: String, body: String = "", apiKey: String? = null): HttpResponse = runBlocking {
        client.post(url(path)) {
            apiKey?.let { header(Constants.HEADER_API_KEY, it) }
            setBody(body)
        }
    }

    internal fun HttpResponse.text(): String = runBlocking { bodyAsText() }
    internal fun HttpResponse.obj(): JsonObject = json.parseToJsonElement(text()).jsonObject
    internal fun JsonObject.str(key: String) = getValue(key).jsonPrimitive.content

    /**
     * Starts collecting [flow] on a scope cancelled after the test, and does not return until the
     * collector is actually subscribed.
     *
     * These are all `MutableSharedFlow`s with no replay: an event emitted before the collector is
     * attached is dropped for good. Launching a collector and immediately driving the server is
     * therefore a race — it passes on a quiet machine and loses the event on a loaded one. Waiting
     * on `subscriptionCount` is the positive signal that the collector is listening; nothing here
     * waits on a duration.
     */
    internal fun <T> collecting(flow: MutableSharedFlow<T>, onEach: (T) -> Unit) {
        val scope = operatorScope ?: CoroutineScope(Dispatchers.IO).also { operatorScope = it }
        scope.launch { flow.collect { onEach(it) } }
        runBlocking {
            withTimeoutOrNull(5_000) { flow.subscriptionCount.first { it > 0 } }
                ?: error("collector never subscribed")
        }
    }

    /**
     * Answers every add/project approval prompt with [allow], and records the items asked about.
     *
     * Without something playing the operator these endpoints never respond — which is exactly what
     * they are supposed to do, and is asserted on its own below.
     */
    internal fun playOperator(allow: Boolean = true): MutableList<ScheduleItem> {
        val asked = mutableListOf<ScheduleItem>()
        collecting(server.onAddToSchedule) {
            asked.add(it.item)
            it.decision.complete(allow)
        }
        collecting(server.onProject) {
            asked.add(it.item)
            it.decision.complete(allow)
        }
        collecting(server.onAddBatchToSchedule) {
            asked.addAll(it.items)
            it.decision.complete(allow)
        }
        return asked
    }

    internal fun song(number: String, title: String, songbook: String = "Hymnal") = SongItem(
        number = number,
        title = title,
        songbook = songbook,
        author = "Newton",
        lyrics = listOf("[Verse 1]", "Amazing grace", "", "{Chorus}", "how sweet the sound"),
    )

    // ── The WebSocket command channel ───────────────────────────────────────────

    /**
     * Opens a session, sends [frames], and collects everything that comes back until [quietMs]
     * passes with nothing new.
     *
     * The channel has no per-command terminator to wait on — a command may answer with an ack, a
     * legacy `{"ok":…}` reply, a broadcast, or nothing at all — so an idle window is the only way
     * to know the reply is complete. It is short on purpose: this is loopback, and it only has to
     * outlast the gap between two frames the server writes back to back.
     */
    internal fun sendOverWebSocket(vararg frames: String, quietMs: Long = 250): List<String> = runBlocking {
        val received = mutableListOf<String>()
        withTimeoutOrNull(quietMs + 10_000) {
            client.webSocket(urlString = "ws://127.0.0.1:$port${Constants.ENDPOINT_WS}") {
                // Drain the connect snapshot first so it is not mistaken for a reply.
                do {
                    val snapshot = withTimeoutOrNull(quietMs) { incoming.receive() }
                } while (snapshot != null)
                frames.forEach { send(Frame.Text(it)) }
                while (true) {
                    val frame = withTimeoutOrNull(quietMs) { incoming.receive() } ?: break
                    if (frame is Frame.Text) received.add(frame.readText())
                }
            }
        }
        received
    }

    /**
     * [sendOverWebSocket] with a device identity, and a hook that runs once the session is open.
     *
     * Blocking is per-device, so these tests need a client the server can tell apart; [beforeSend]
     * exists for the case the operator blocks a device that is *already* connected, which the
     * handshake check cannot see. Tolerates the server closing the session, which is the whole
     * point of one of the tests below.
     */
    internal fun sendAsDevice(
        deviceId: String,
        vararg frames: String,
        quietMs: Long = 250,
        beforeSend: () -> Unit = {},
    ): List<String> = runBlocking {
        val received = mutableListOf<String>()
        withTimeoutOrNull(quietMs + 10_000) {
            runCatching {
                client.webSocket(
                    urlString = "ws://127.0.0.1:$port${Constants.ENDPOINT_WS}",
                    request = { header(Constants.HEADER_DEVICE_ID, deviceId) },
                ) {
                    while (true) {
                        val frame = withTimeoutOrNull(quietMs) { incoming.receive() } ?: break
                        if (frame is Frame.Text) received.add(frame.readText())
                    }
                    beforeSend()
                    frames.forEach { send(Frame.Text(it)) }
                    while (true) {
                        val frame = withTimeoutOrNull(quietMs) { incoming.receive() } ?: break
                        if (frame is Frame.Text) received.add(frame.readText())
                    }
                }
            }
        }
        received
    }

    internal fun command(type: String, payload: String = "", commandId: String? = null): String =
        json.encodeToString(
            WebSocketMessage.serializer(),
            WebSocketMessage(type = type, payload = payload, commandId = commandId),
        )

    /** The acknowledgement carried back for [commandId], if one was sent. */
    internal fun List<String>.ackFor(commandId: String): CommandAckPayload? =
        mapNotNull { runCatching { json.decodeFromString(WebSocketMessage.serializer(), it) }.getOrNull() }
            .filter { it.type == Constants.WS_EVENT_COMMAND_ACK }
            .mapNotNull {
                runCatching {
                    json.decodeFromString(
                        CommandAckPayload.serializer(),
                        it.payload,
                    )
                }.getOrNull()
            }
            .firstOrNull { it.commandId == commandId }

    internal fun loadBible(translation: String = "KJV"): File {
        val dir = Files.createTempDirectory("cp-server-bible").toFile()
        server.updateBible(SpbFixture.loadedBible(dir), translation)
        return dir
    }

    internal fun loadPictures(vararg names: String): File {
        val dir = Files.createTempDirectory("cp-server-pictures").toFile()
        val files = names.map { name ->
            File(dir, name).also { file ->
                // A real, decodable 1×1 image — the endpoint serves the bytes as they are.
                javax.imageio.ImageIO.write(
                    java.awt.image.BufferedImage(1, 1, java.awt.image.BufferedImage.TYPE_INT_RGB),
                    file.extension.ifEmpty { "jpg" },
                    file,
                )
            }
        }
        server.updatePictures("folder-1", "Baptism", dir.absolutePath, files)
        return dir
    }
}
