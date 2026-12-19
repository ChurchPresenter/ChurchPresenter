package org.churchpresenter.server

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.header
import io.ktor.http.HttpMethod
import io.ktor.http.isSuccess
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.ClosedReceiveChannelException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.diagnostics.CrashReporter
import org.churchpresenter.diagnostics.Log
import org.churchpresenter.settings.utils.Constants
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

enum class InstanceLinkStatus { DISCONNECTED, CONNECTING, CONNECTED, ERROR }

/**
 * Connects to another ChurchPresenter instance's [CompanionServer] as just another authenticated
 * WebSocket client — the exact protocol a mobile companion device already uses (same `/ws` route,
 * same API-key/device-id headers). Mirrors the primary's live content locally via the callbacks
 * below, and can push new schedule items back through the primary's existing add-to-schedule
 * approval flow ([sendAddToSchedule]).
 *
 * Connect/reconnect loop modeled directly on [org.churchpresenter.app.churchpresenter.viewmodel.BibleEngineClient],
 * which already does this shape of thing (Ktor CIO client, generation-guarded reconnect loop)
 * against another local server.
 */
class InstanceLinkClient(
    private val onStatusChanged: (InstanceLinkStatus) -> Unit,
    private val onScheduleUpdated: (List<ScheduleItemDto>) -> Unit,
    private val onLiveStateUpdated: (LiveStateDto) -> Unit,
    private val onDisplayCleared: () -> Unit,
    private val onSongSectionSelected: (Int) -> Unit,
    private val onPresentationSlideChanged: (
        id: String,
        index: Int,
        total: Int,
        isPlaying: Boolean,
        isLive: Boolean,
    ) -> Unit,
    /** The primary's song catalogue, sent on connect and whenever it changes. */
    private val onSongsUpdated: (SongCatalogResponse) -> Unit = {},
    /** Every decoded WS message — application-level liveness ("last update Xs ago" in the UI). */
    private val onMessageReceived: () -> Unit = {},
    /** A reconnect was scheduled [delayMs] from now — drives the "reconnecting in Xs" indicator. */
    private val onReconnectScheduled: (delayMs: Long) -> Unit = {},
    /**
     * Cache-invalidation signals: the primary's bible/pictures/backgrounds changed, so any
     * locally cached copy is stale and must be re-fetched. Note the connect snapshot re-sends
     * bible_updated/pictures_updated on every (re)connection — deliberately: one re-download
     * per connect is exactly what fixes caches that were previously trusted forever.
     */
    private val onBibleUpdated: () -> Unit = {},
    private val onSecondaryBibleUpdated: () -> Unit = {},
    private val onPicturesUpdated: () -> Unit = {},
    private val onBackgroundsUpdated: () -> Unit = {},
    /** A controller-mode command was rejected or could not be delivered — surfaced as a toast. */
    private val onCommandFailed: (commandType: String, reason: String?) -> Unit = { _, _ -> },
    /** The primary never acked a command (older version?) — fired at most once per connection. */
    private val onCommandNoAck: () -> Unit = {},
) : InstanceLinkCommands, InstanceLinkFetches {
    private companion object {
        /** Protocol-level WS ping cadence; a dead link surfaces within ~[WS_TIMEOUT_MS]. */
        const val WS_PING_INTERVAL_MS = 10_000L
        const val WS_TIMEOUT_MS = 20_000L

        /** Reconnect backoff: 1s doubling up to this cap, with ±20% jitter. */
        const val MAX_RECONNECT_DELAY_MS = 30_000L

        /** How long a controller-mode command waits for its command_ack before soft-warning. */
        const val ACK_TIMEOUT_MS = 5_000L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val httpClient = HttpClient(CIO) {
        install(WebSockets) { pingIntervalMillis = WS_PING_INTERVAL_MS }
        install(HttpTimeout) { connectTimeoutMillis = 5_000 }
    }
    private val json = Json { ignoreUnknownKeys = true }

    /** The REST fetches, which this client answers [InstanceLinkFetches] with. */
    private val fetches = InstanceLinkHttpFetches(httpClient, json)

    private var connectJob: Job? = null

    @Volatile private var session: DefaultClientWebSocketSession? = null

    // Commands awaiting their command_ack, keyed by commandId. Cancelled when the session ends.
    private val pendingAcks = ConcurrentHashMap<String, CompletableDeferred<CommandAckPayload>>()

    // A primary running an older version never acks — warn once per connection, not per command.
    @Volatile private var ackTimeoutNotified = false

    // Bumped on every connect()/disconnect() so a stale, cooperatively-cancelling old loop
    // iteration can't clobber a newer connection's state (Socket/WS reads aren't real suspension
    // points, so cancellation alone isn't enough) — same guard CompanionSatelliteClient uses.
    @Volatile private var generation = 0L

    /**
     * Starts (or restarts) the link to the primary instance's CompanionServer.
     *
     * [host] goes through [normalizePrimaryHost] first, so a host saved as `host:port` or a whole
     * URL before the dialog cleaned its field still connects; [port] stays the port.
     */
    fun connect(host: String, port: Int, apiKey: String, deviceId: String, reconnectDelayMs: Long) {
        disconnect()
        val primaryHost = normalizePrimaryHost(host).host
        fetches.target(primaryHost, port, apiKey)
        val myGeneration = ++generation
        connectJob = scope.launch {
            connectLoop(PrimaryAddress(primaryHost, port, apiKey, deviceId), reconnectDelayMs, myGeneration)
        }
    }

    /** Where the primary is, and who this follower says it is when it gets there. */
    private data class PrimaryAddress(val host: String, val port: Int, val apiKey: String, val deviceId: String)

    private suspend fun connectLoop(primary: PrimaryAddress, reconnectDelayMs: Long, myGeneration: Long) {
        val host = primary.host
        val port = primary.port
        val apiKey = primary.apiKey
        val deviceId = primary.deviceId
        // A peer that's simply offline (not started yet, or closed) is an expected, benign state —
        // don't let the retry cadence flood Sentry with one warning per attempt. When a streak is
        // reported is ConnectFailures.shouldReportConnectFailure's decision; reset once connected again.
        var consecutiveFailures = 0
        fun connectFailed(e: Exception) {
            consecutiveFailures++
            val reason = ConnectFailures.connectFailureReason(e)
            Log.warn("InstanceLink", "connect to ws://$host:$port${Constants.ENDPOINT_WS} failed — $reason")
            val failureKind = ConnectFailures.classifyConnectFailure(e)
            if (ConnectFailures.shouldReportConnectFailure(failureKind, consecutiveFailures)) {
                CrashReporter.reportWarning(
                    "InstanceLink: connection failed",
                    tags = mapOf(
                        "subsystem" to "instance_link",
                        "consecutive_failures" to consecutiveFailures.toString(),
                        "failure_kind" to failureKind,
                        "exception" to e.javaClass.name,
                    ),
                    extras = mapOf("reason" to ConnectFailures.describeConnectFailure(e)),
                )
            }
            InstanceLinkLogger.log(
                InstanceLinkLogSide.FOLLOWER,
                "connect_result",
                mapOf("success" to false, "host" to host, "port" to port, "reason" to reason),
            )
        }
        // Exponential reconnect backoff (1s doubling to MAX_RECONNECT_DELAY_MS, ±20% jitter so
        // multiple followers don't hammer a restarting primary in lockstep). The reconnectDelayMs
        // setting acts as the FLOOR of the backoff, not a fixed cadence.
        var attempt = 0
        while (scope.isActive && generation == myGeneration) {
            onStatusChanged(InstanceLinkStatus.CONNECTING)
            InstanceLinkLogger.log(
                InstanceLinkLogSide.FOLLOWER,
                "connect_attempt",
                mapOf("host" to host, "port" to port),
            )
            try {
                httpClient.webSocket(
                    method = HttpMethod.Get,
                    host = host,
                    port = port,
                    path = Constants.ENDPOINT_WS,
                    request = {
                        if (apiKey.isNotEmpty()) header(Constants.HEADER_API_KEY, apiKey)
                        header(Constants.HEADER_DEVICE_ID, deviceId)
                        header(Constants.HEADER_CLIENT_ROLE, Constants.CLIENT_ROLE_INSTANCE_LINK)
                    },
                ) {
                    if (generation != myGeneration) return@webSocket
                    // Read timeout pairs with the plugin's ping interval: a half-open link (NAT
                    // drop, primary hard-crash) closes this session within ~WS_TIMEOUT_MS instead
                    // of showing CONNECTED with frozen content until the OS gives up.
                    timeoutMillis = WS_TIMEOUT_MS
                    session = this
                    consecutiveFailures = 0
                    attempt = 0
                    ackTimeoutNotified = false
                    onStatusChanged(InstanceLinkStatus.CONNECTED)
                    InstanceLinkLogger.log(
                        InstanceLinkLogSide.FOLLOWER,
                        "connect_result",
                        mapOf(
                            "success" to true,
                            "host" to host,
                            "port" to port,
                            "pingIntervalMs" to WS_PING_INTERVAL_MS,
                            "timeoutMs" to WS_TIMEOUT_MS,
                        ),
                    )
                    for (frame in incoming) {
                        if (generation != myGeneration) break
                        if (frame is Frame.Text) handleMessage(frame.readText())
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                // Unreachable, refused, timed out, or the link dropped.
                connectFailed(e)
            } catch (e: IllegalStateException) {
                // Ktor's WebSocketException, for a refused upgrade.
                connectFailed(e)
            } catch (e: IllegalArgumentException) {
                // ktor CIO's UnresolvedAddressException, for an address that does not resolve. A
                // frame that is not JSON never gets here: handleMessage drops it.
                connectFailed(e)
            } catch (e: ClosedReceiveChannelException) {
                connectFailed(e)
            }
            session = null
            failPendingAcks()
            if (generation != myGeneration) return
            onStatusChanged(InstanceLinkStatus.ERROR)
            if (!scope.isActive) break
            val base = (1_000L shl attempt.coerceAtMost(5)).coerceAtMost(MAX_RECONNECT_DELAY_MS)
            val delayMs = (base * Random.nextDouble(0.8, 1.2)).toLong().coerceAtLeast(reconnectDelayMs)
            attempt++
            InstanceLinkLogger.log(
                InstanceLinkLogSide.FOLLOWER,
                "reconnect_backoff",
                mapOf("host" to host, "port" to port, "attempt" to attempt, "delayMs" to delayMs),
            )
            onReconnectScheduled(delayMs)
            delay(delayMs)
        }
    }

    /** Decodes one payload, logging the decode failure the follower log expects, or null. */
    private fun <T> decodePayload(payload: String, context: String, serializer: KSerializer<T>): T? {
        val decoded = runCatching { json.decodeFromString(serializer, payload) }.getOrNull()
        if (decoded == null) {
            InstanceLinkLogger.log(
                InstanceLinkLogSide.FOLLOWER,
                "ws_message_decode_failed",
                mapOf("context" to context),
            )
        }
        return decoded
    }

    internal fun handleMessage(raw: String) {
        val msg = decodePayload(raw, "envelope", WebSocketMessage.serializer()) ?: return
        InstanceLinkLogger.log(InstanceLinkLogSide.FOLLOWER, "ws_message_received", mapOf("type" to msg.type))
        onMessageReceived()
        when (msg.type) {
            Constants.WS_EVENT_SCHEDULE_UPDATED ->
                decodePayload(msg.payload, "schedule", ScheduleResponse.serializer())
                    ?.let { onScheduleUpdated(it.items) }
            Constants.WS_EVENT_LIVE_STATE_CHANGED ->
                decodePayload(msg.payload, "live_state", LiveStateDto.serializer())
                    ?.let { onLiveStateUpdated(it) }
            Constants.WS_EVENT_SONGS_UPDATED ->
                decodePayload(msg.payload, "song_catalog", SongCatalogResponse.serializer())
                    ?.let { onSongsUpdated(it) }
            Constants.WS_EVENT_DISPLAY_CLEARED -> onDisplayCleared()
            Constants.WS_EVENT_BIBLE_UPDATED -> onBibleUpdated()
            Constants.WS_EVENT_SECONDARY_BIBLE_UPDATED -> onSecondaryBibleUpdated()
            Constants.WS_EVENT_PICTURES_UPDATED -> onPicturesUpdated()
            Constants.WS_EVENT_BACKGROUNDS_UPDATED -> onBackgroundsUpdated()
            Constants.WS_EVENT_COMMAND_ACK ->
                decodePayload(msg.payload, "command_ack", CommandAckPayload.serializer())
                    ?.let { ack -> pendingAcks.remove(ack.commandId)?.complete(ack) }
            Constants.WS_EVENT_SONG_SECTION_SELECTED ->
                msg.payload.toIntOrNull()?.let { onSongSectionSelected(it) }
            Constants.WS_EVENT_PRESENTATION_SLIDE_CHANGED -> handlePresentationSlideChanged(msg.payload)
        }
    }

    private fun handlePresentationSlideChanged(payload: String) {
        val obj = runCatching { json.parseToJsonElement(payload).jsonObject }.getOrNull() ?: return
        val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return
        val index = obj["index"]?.jsonPrimitive?.intOrNull ?: return
        val total = obj["total"]?.jsonPrimitive?.intOrNull ?: return
        val isPlaying = obj["isPlaying"]?.jsonPrimitive?.booleanOrNull ?: false
        val isLive = obj["isLive"]?.jsonPrimitive?.booleanOrNull ?: false
        onPresentationSlideChanged(id, index, total, isPlaying, isLive)
    }

    /**
     * Sends a new item to the primary's schedule — still subject to the primary operator's
     * existing approval dialog (same [Constants.WS_CMD_ADD_TO_SCHEDULE] flow a mobile client uses).
     * The primary acks "pending_approval" when queued; the operator's eventual decision is
     * observed via the next schedule_updated broadcast (a denial is the absence of one).
     */
    override fun sendAddToSchedule(item: ScheduleItem, index: Int?) {
        sendCommand(
            Constants.WS_CMD_ADD_TO_SCHEDULE,
            json.encodeToString(AddToScheduleRequest.serializer(), AddToScheduleRequest(item, index)),
        )
    }

    /**
     * Requests removal of an item from the primary's schedule — subject to the same
     * approval flow as [sendAddToSchedule] (same [Constants.WS_CMD_REMOVE_FROM_SCHEDULE] gate a
     * mobile client would go through). Fire-and-forget: approval/denial is observed indirectly via
     * the next schedule_updated broadcast.
     */
    override fun sendRemoveFromSchedule(id: String) {
        sendCommand(
            Constants.WS_CMD_REMOVE_FROM_SCHEDULE,
            json.encodeToString(RemoveFromScheduleRequest.serializer(), RemoveFromScheduleRequest(id)),
        )
    }

    /**
     * Sends a command to the primary and awaits its command_ack (correlated by a generated
     * commandId). Failures surface through [onCommandFailed] instead of being silently dropped;
     * a primary that never acks (older version) triggers [onCommandNoAck] once per connection.
     */
    private fun sendCommand(type: String, payload: String) {
        val activeSession = session
        if (activeSession == null) {
            InstanceLinkLogger.log(
                InstanceLinkLogSide.FOLLOWER,
                "ws_command_dropped",
                mapOf("type" to type, "reason" to "not_connected"),
            )
            onCommandFailed(type, "not_connected")
            return
        }
        val commandId = UUID.randomUUID().toString()
        val ackDeferred = CompletableDeferred<CommandAckPayload>()
        pendingAcks[commandId] = ackDeferred
        scope.launch {
            InstanceLinkLogger.log(
                InstanceLinkLogSide.FOLLOWER,
                "ws_command_sent",
                mapOf("type" to type, "commandId" to commandId),
            )
            val sent = runCatching {
                activeSession.send(
                    Frame.Text(
                        json.encodeToString(
                            WebSocketMessage.serializer(),
                            WebSocketMessage(type = type, payload = payload, commandId = commandId),
                        ),
                    ),
                )
            }.isSuccess
            if (!sent) {
                pendingAcks.remove(commandId)
                onCommandFailed(type, "send_failed")
                return@launch
            }
            val ack = withTimeoutOrNull(ACK_TIMEOUT_MS) { runCatching { ackDeferred.await() }.getOrNull() }
            pendingAcks.remove(commandId)
            when {
                ack == null -> {
                    InstanceLinkLogger.log(
                        InstanceLinkLogSide.FOLLOWER,
                        "command_ack_timeout",
                        mapOf("type" to type, "commandId" to commandId),
                    )
                    if (!ackTimeoutNotified) {
                        ackTimeoutNotified = true
                        onCommandNoAck()
                    }
                }
                ack.ok -> InstanceLinkLogger.log(
                    InstanceLinkLogSide.FOLLOWER,
                    "command_ack",
                    mapOf("type" to type, "commandId" to commandId, "ok" to true, "reason" to ack.reason),
                )
                else -> {
                    InstanceLinkLogger.log(
                        InstanceLinkLogSide.FOLLOWER,
                        "command_ack",
                        mapOf("type" to type, "commandId" to commandId, "ok" to false, "reason" to ack.reason),
                    )
                    onCommandFailed(type, ack.reason)
                }
            }
        }
    }

    /** Cancels every command still waiting for an ack — the session that could deliver one is gone. */
    private fun failPendingAcks() {
        val waiting = pendingAcks.values.toList()
        pendingAcks.clear()
        waiting.forEach { it.cancel() }
    }

    /**
     * Instance Link "Controller" mode — Controller mode drives the primary's live output the same
     * way an already-trusted mobile companion device can, using the exact same WS commands the
     * primary already fully supports for any authenticated client (no CompanionServer changes needed).
     */

    /** Universal "go live with this new item" — [Constants.WS_CMD_PROJECT], approval-gated on the
     *  primary the first time this device is seen (same [dialogs.RemoteEventDialog] flow a mobile
     *  client goes through), instant afterwards once trusted. Covers Bible/Songs/Pictures/
     *  Presentations/Media alike via the primary's existing per-subtype `executeProjectItem` dispatch. */
    override fun sendProject(item: ScheduleItem) {
        sendCommand(Constants.WS_CMD_PROJECT, json.encodeToString(ProjectRequest.serializer(), ProjectRequest(item)))
    }

    /** Instantly displays a Bible verse — [Constants.WS_CMD_SELECT_BIBLE_VERSE], no approval gate on
     *  the primary (same as a mobile client). Used for every verse go-live in Controller mode, not
     *  just the first — the command is already instant either way. */
    override fun sendSelectBibleVerse(
        bookName: String,
        chapter: Int,
        verseNumber: Int,
        verseText: String,
        verseRange: String,
    ) {
        sendCommand(
            Constants.WS_CMD_SELECT_BIBLE_VERSE,
            json.encodeToString(
                SelectBibleVerseRequest.serializer(),
                SelectBibleVerseRequest(bookName, chapter, verseNumber, verseText, verseRange),
            ),
        )
    }

    /** Instantly displays a picture — [Constants.WS_CMD_SELECT_PICTURE], no approval gate. */
    override fun sendSelectPicture(folderId: String, index: Int, fileName: String?) {
        sendCommand(
            Constants.WS_CMD_SELECT_PICTURE,
            json.encodeToString(SelectPictureRequest.serializer(), SelectPictureRequest(folderId, index, fileName)),
        )
    }

    /** Instantly navigates within an already-live song — [Constants.WS_CMD_SELECT_SONG_SECTION], no
     *  approval gate. Picking a *different* song still needs [sendProject] first. [lineIndex] carries
     *  "one line at a time" display-mode navigation (-1 = section-level only, no specific line). */
    override fun sendSelectSongSection(number: String, section: Int, lineIndex: Int) {
        sendCommand(
            Constants.WS_CMD_SELECT_SONG_SECTION,
            json.encodeToString(
                SelectSongSectionRequest.serializer(),
                SelectSongSectionRequest(number, section, lineIndex),
            ),
        )
    }

    /** Instantly navigates within an already-live presentation — [Constants.WS_CMD_SELECT_SLIDE], no
     *  approval gate. Picking a *different* presentation still needs [sendProject] first. */
    override fun sendSelectSlide(id: String, index: Int) {
        sendCommand(
            Constants.WS_CMD_SELECT_SLIDE,
            json.encodeToString(SelectSlideRequest.serializer(), SelectSlideRequest(id, index)),
        )
    }

    /** Instantly clears the primary's display — [Constants.WS_CMD_CLEAR], no payload, no approval gate. */
    override fun sendClear() {
        sendCommand(Constants.WS_CMD_CLEAR, "")
    }

    /** Toggles Bible hold on the primary — [Constants.WS_CMD_BIBLE_HOLD]. No formal DTO exists for
     *  this on the primary either (it parses the raw `{"hold":bool}` JSON directly), so this builds
     *  the same ad-hoc payload rather than introducing a serializer class for a single boolean. */
    override fun sendBibleHold(hold: Boolean) {
        sendCommand(Constants.WS_CMD_BIBLE_HOLD, """{"hold":$hold}""")
    }

    /** Advances/retreats whatever picture folder or presentation the primary currently has live —
     *  no payload, no id. Unlike [sendSelectPicture]/[sendSelectSlide], these don't need the
     *  primary's internally-assigned folderId/presentationId (which a Controller has no way to
     *  learn), since they operate on "whatever is live now" rather than a specific item. */
    override fun sendNextPicture() = sendCommand(Constants.WS_CMD_NEXT_PICTURE, "")
    override fun sendPreviousPicture() = sendCommand(Constants.WS_CMD_PREVIOUS_PICTURE, "")
    override fun sendNextSlide() = sendCommand(Constants.WS_CMD_NEXT_SLIDE, "")
    override fun sendPreviousSlide() = sendCommand(Constants.WS_CMD_PREVIOUS_SLIDE, "")

    override fun mediaStreamUrl(mediaId: String): String? = fetches.mediaStreamUrl(mediaId)
    override suspend fun fetchSongDetail(number: String, songbook: String) = fetches.fetchSongDetail(number, songbook)
    override suspend fun fetchPictureImageBytes(folderId: String, index: Int) =
        fetches.fetchPictureImageBytes(folderId, index)
    override suspend fun fetchPresentationSlideBytes(id: String, index: Int) =
        fetches.fetchPresentationSlideBytes(id, index)
    override suspend fun fetchBibleFile() = fetches.fetchBibleFile()
    override suspend fun fetchSecondaryBibleFile() = fetches.fetchSecondaryBibleFile()
    override suspend fun fetchBibleTranslations() = fetches.fetchBibleTranslations()
    override suspend fun fetchLowerThirdJson(name: String) = fetches.fetchLowerThirdJson(name)
    override suspend fun fetchBackgroundSettings() = fetches.fetchBackgroundSettings()
    override suspend fun fetchBackgroundAsset(slot: String, isVideo: Boolean) =
        fetches.fetchBackgroundAsset(slot, isVideo)

    /** Stops the link without disposing the underlying HTTP client (safe to [connect] again). */
    fun disconnect() {
        generation++
        connectJob?.cancel()
        connectJob = null
        session = null
        failPendingAcks()
        onStatusChanged(InstanceLinkStatus.DISCONNECTED)
    }

    fun dispose() {
        disconnect()
        runCatching { httpClient.close() }
        scope.cancel()
    }
}
