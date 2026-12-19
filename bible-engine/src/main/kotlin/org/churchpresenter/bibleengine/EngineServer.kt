package org.churchpresenter.bibleengine

import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import org.churchpresenter.bibleengine.bible.EngineTranslation
import org.churchpresenter.bibleengine.bible.SpbLoader
import org.churchpresenter.bibleengine.detection.BookResolver
import org.churchpresenter.bibleengine.engine.DetectionEngine
import org.churchpresenter.bibleengine.engine.DetectionLogger
import org.churchpresenter.bibleengine.socket.Broadcaster
import org.churchpresenter.bibleengine.socket.SttSocketClient
import org.churchpresenter.bibleengine.socket.bibleEngineSocket
import org.churchpresenter.bibleengine.version.VersionCorpus
import org.churchpresenter.bibleengine.version.VersionCorpusLoader
import org.churchpresenter.bibleengine.version.VersionScorer
import java.io.File
import java.net.URISyntaxException
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference

/**
 * Handle to a running engine instance; call [stop] to shut it (and its STT client) down.
 * [boundPort] is the port the WS server actually bound (may differ from the requested one when that
 * was taken) — local clients connect there. Public so a client's tests can stand one in for a real
 * engine; only [EngineServer.start] makes one that runs.
 */
class EngineHandle(val boundPort: Int, private val stopFn: () -> Unit) {
    fun stop() { runCatching { stopFn() } }
}

/**
 * Starts the Bible Lookup Engine in-process, **non-blocking**, and returns a handle (or null on a
 * fatal config error). Used by [main] for standalone runs and by ChurchPresenter, which starts the
 * engine in-process when STT connects and talks to it over the WebSocket.
 */
object EngineServer {
    /** How many ports from the requested one are tried before giving up. */
    private const val PORT_ATTEMPTS = 10

    /** The WebSocket server's stop: the grace period, then the hard timeout. */
    private const val STOP_GRACE_MS = 500L
    private const val STOP_TIMEOUT_MS = 1000L

    /**
     * Why the last [start] returned null, or null when it did not. The start's caller reports a
     * failed start, and without this every cause -- no Bible folder, no translation loaded, no free
     * port, a bad STT url -- read as a port collision.
     */
    @Volatile var lastFailure: String? = null
        private set

    private fun failed(reason: String): EngineHandle? {
        System.err.println("bible-engine: $reason")
        lastFailure = reason
        return null
    }

    fun start(sttUrl: String, bibleRoot: String, port: Int, bibleFiles: List<String> = emptyList()): EngineHandle? {
        lastFailure = null
        if (bibleRoot.isBlank()) return failed("bible root not configured")
        Config.bibleRoot = bibleRoot
        Config.sttServerUrl = sttUrl

        // Book names are registered from every SPB (cheap header scan), but full verse data + BM25
        // index are built only for the requested bibles (ChurchPresenter's primary + secondary).
        BookResolver.register(SpbLoader.scanAllBookManifests())
        val translations = SpbLoader.loadSelected(bibleFiles)
        if (translations.isEmpty()) return failed("no translations loaded from $bibleRoot")
        Config.loadedBibles = translations.map { it.id }

        // Version detection recognizes translations beyond the two indexed above — the reader's
        // bible is often not one the operator loaded. Built on a background thread because it scans
        // every .spb in the folder; until it lands no version is reported, which costs nothing.
        val versionCorpus = AtomicReference(VersionCorpus.EMPTY)
        if (Config.versionDetectionEnabled) {
            Thread({
                runCatching {
                    VersionCorpusLoader.load(
                        priorityFiles = bibleFiles,
                        onSkip = { name, reason ->
                            System.err.println("bible-engine: version corpus skipped $name — $reason")
                        },
                    )
                }
                    .onSuccess {
                        versionCorpus.set(it)
                        System.err.println(versionCorpusReport(it.labels))
                    }
                    .onFailure { System.err.println("bible-engine: version corpus failed to build — ${it.message}") }
            }, "ble-version-corpus").apply { isDaemon = true }.start()
        }
        return startServing(sttUrl, bibleRoot, port, translations, versionCorpus)
    }

    /**
     * Builds the detection engine over [translations], binds its WebSocket server on the first free
     * port from [port], and connects the STT client when [sttUrl] is set. Null when no port in the
     * range is free or the STT url does not parse.
     */
    private fun startServing(
        sttUrl: String,
        bibleRoot: String,
        port: Int,
        translations: List<EngineTranslation>,
        versionCorpus: AtomicReference<VersionCorpus>,
    ): EngineHandle? {
        val broadcaster = Broadcaster()
        val detectionEngine = DetectionEngine(
            translations,
            versionCorpus = versionCorpus::get,
            onVersionChanged = { verdict ->
                broadcaster.broadcastVersion(
                    if (verdict == null) {
                        """{"type":"version_detected","version":null,"versionId":null,"confidence":null}"""
                    } else {
                        """{"type":"version_detected","version":"${jsonEscape(verdict.label)}",""" +
                            """"versionId":"${jsonEscape(verdict.id)}","confidence":${verdict.confidence},""" +
                            """"shares":[${verdict.shares.joinToString(",")}]}"""
                    },
                )
            },
        )
        // Grow a labeled corpus for free: every emitted detection + its triggering text is appended
        // here, so each live service becomes regression data without manual annotation.
        DetectionLogger.path = File(bibleRoot, "detection-log.jsonl").absolutePath

        // ALL detection-state mutation (DetectionEngine.utterances, Stabilizer maps, Config
        // tuning) is confined to this one thread — the invariant that makes the engine safe
        // with multiple WS clients + the Socket.IO STT thread without any locking.
        val detectionExecutor = Executors.newSingleThreadExecutor { r ->
            Thread(r, "ble-detection").apply { isDaemon = true }
        }
        val detectionDispatcher = detectionExecutor.asCoroutineDispatcher()
        val detectionScope = CoroutineScope(SupervisorJob() + detectionDispatcher)

        fun statusJson(sttConnected: Boolean): String =
            """{"type":"engine_status","sttConnected":$sttConnected,"sttConfigured":${sttUrl.isNotBlank()}}"""

        // Bind the WS server BEFORE connecting the STT client (so we never leak a detecting-but-
        // unreachable STT client). The requested port may be taken — most commonly because it
        // collides with ChurchPresenter's Companion server — so try a small range and use the first
        // free port. Local clients learn the actual port via EngineHandle.boundPort.
        val bound = (port until port + PORT_ATTEMPTS).firstNotNullOfOrNull { p ->
            runCatching {
                embeddedServer(Netty, port = p) {
                    install(WebSockets) {
                        pingPeriodMillis = 30_000
                        timeoutMillis = 60_000
                        maxFrameSize = Long.MAX_VALUE
                        masking = false
                    }
                    routing { bibleEngineSocket(detectionEngine, broadcaster, detectionDispatcher) }
                }.start(wait = false)
            }.getOrNull()?.let { it to p }
        }
        if (bound == null) return failed("failed to bind WS server on ports $port..${port + PORT_ATTEMPTS - 1}")
        val (server, boundPort) = bound
        if (boundPort != port) System.err.println("bible-engine: port $port busy — bound on $boundPort instead")
        Config.outputPort = boundPort
        // Initial status (also replayed to every late-joining client by the Broadcaster):
        // not connected to STT yet; sttConfigured=false tells consumers a blank STT url is a
        // deliberate WS-input-only setup, not an error.
        broadcaster.broadcastStatus(statusJson(sttConnected = false))

        val sttClient: SttSocketClient? =
            try {
                if (sttUrl.isNotBlank()) {
                    SttSocketClient(
                        sttUrl,
                        detectionEngine,
                        broadcaster,
                        detectionScope,
                        onSttStatus = { connected -> broadcaster.broadcastStatus(statusJson(connected)) },
                    ).also { it.connect() }
                } else {
                    null
                }
            } catch (e: URISyntaxException) {
                // IO.socket's one failure: the url does not parse. Connecting itself is asynchronous.
                runCatching { server.stop(STOP_GRACE_MS, STOP_TIMEOUT_MS) }
                runCatching { broadcaster.close() }
                runCatching { detectionScope.cancel() }
                runCatching { detectionExecutor.shutdown() }
                return failed("failed to connect STT client — ${e.message}")
            }

        return EngineHandle(boundPort) {
            runCatching { sttClient?.disconnect() }
            runCatching { server.stop(STOP_GRACE_MS, STOP_TIMEOUT_MS) }
            runCatching { broadcaster.close() }
            runCatching { detectionScope.cancel() }
            runCatching { detectionExecutor.shutdown() }
            runCatching { detectionEngine.shutdown() }
        }
    }

    /**
     * One startup line saying whether version detection can actually produce an answer.
     *
     * Without it the feature is indistinguishable from broken on a folder that cannot support it:
     * [VersionScorer] needs two renderings of a verse to weigh one against the other,
     * so a corpus below that reports nothing, forever, and says so nowhere. Counting the corpus is
     * necessary but not sufficient — the two must also be in the language being read, which only the
     * scorer can know — hence the wording of the size-1 case.
     */
    internal fun versionCorpusReport(labels: List<String>): String = when (labels.size) {
        0 -> "bible-engine: version detection inactive — no bibles could be indexed from ${Config.bibleRoot}"
        1 -> "bible-engine: version detection inactive — corpus holds only ${labels[0]}; " +
            "reporting a version needs at least two DIFFERENT translations in the language being read"
        else -> "bible-engine: version corpus ready — ${labels.size} translations: ${labels.joinToString(", ")}"
    }

    /** Minimal escaping for the two version fields, which are Bible abbreviations and derived ids. */
    private fun jsonEscape(s: String): String =
        s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ").replace("\r", " ")
}
