package org.churchpresenter.calendar.sync

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import java.io.UncheckedIOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

/** One HTTP exchange, reduced to what the client reads; [ray] is Cloudflare's id for the request. */
class RelayReply(val status: Int, val body: String, val etag: String = "", val ray: String = "")

/**
 * The one step that reaches the network, taken as a parameter so the client's sequencing — which
 * header goes where, what each status means — runs in a test against a stand-in.
 */
fun interface RelayTransport {
    fun send(method: String, url: String, headers: Map<String, String>, body: String?): RelayReply
}

/**
 * [RelayTransport] over the JDK client; TLS only. The client is made on the first call, not with the
 * app: making one opens a local socket, and a computer that refuses it must only lose the sync.
 */
class HttpRelayTransport(
    private val timeout: Duration = Duration.ofSeconds(DEFAULT_TIMEOUT_SECONDS),
    client: HttpClient? = null,
) : RelayTransport {
    private val http: HttpClient by lazy {
        client ?: HttpClient.newBuilder()
            .connectTimeout(timeout)
            // A host that moved -- apex to www -- must not read as a reply of its own.
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build()
    }

    override fun send(method: String, url: String, headers: Map<String, String>, body: String?): RelayReply {
        val uri = relayUri(url)
        val request = HttpRequest.newBuilder(uri).timeout(timeout)
        headers.forEach { (name, value) -> request.header(name, value) }
        val publisher = body?.let(HttpRequest.BodyPublishers::ofString) ?: HttpRequest.BodyPublishers.noBody()
        request.method(method, publisher)
        val response = try {
            http.send(request.build(), HttpResponse.BodyHandlers.ofString())
        } catch (e: UncheckedIOException) {
            throw IOException(e.message, e)
        }
        val replyHeaders = response.headers()
        return RelayReply(
            response.statusCode(),
            response.body(),
            replyHeaders.firstValue("ETag").orElse(""),
            replyHeaders.firstValue("cf-ray").orElse(""),
        )
    }

    private companion object {
        const val DEFAULT_TIMEOUT_SECONDS = 10L
    }
}

/**
 * [url] as the URI a relay call goes to, or [RelayFailure.Misconfigured] when it is not an
 * `https://` address with a host -- blank, unparseable or plain http. A setting, not a bug: every
 * caller already ends a round on a [RelayFailure] with a status, so it must not surface as anything
 * else. There is no plain-http exception for a local relay; none is used.
 */
internal fun relayUri(url: String): URI {
    val uri = try {
        URI.create(url)
    } catch (e: IllegalArgumentException) {
        throw RelayFailure.Misconfigured(e)
    }
    if (!uri.scheme.equals("https", ignoreCase = true) || uri.host.isNullOrBlank()) {
        throw RelayFailure.Misconfigured()
    }
    return uri
}

/** Why a call did not succeed, as the caller has to tell them apart. */
sealed class RelayFailure(message: String, cause: Throwable? = null) : Exception(message, cause) {
    /** The desktop token was refused: this instance no longer knows us. Stop and ask to re-pair. */
    class Unauthorized : RelayFailure("relay refused the desktop token")

    /** The instance id is already registered to another desktop. */
    class Taken : RelayFailure("instance id already registered")

    /** This address is refused for the rest of the day -- too many wrong keys from it. */
    class Banned : RelayFailure("this address is blocked by the relay for the rest of the day")

    /** The relay did not accept the client key; fetch a fresh one and try again. */
    class ClientKey(detail: String = "relay refused the client key") : RelayFailure(detail)

    /** The relay moved on since our cursor; pull again before pushing. */
    class Conflict : RelayFailure("relay state changed since last pull")

    class Rejected(val status: Int, val detail: String, cause: Throwable? = null, val call: RelayCall? = null) :
        RelayFailure("relay rejected the request ($status): $detail", cause)

    class Unreachable(cause: Throwable) : RelayFailure("relay unreachable: ${cause.message}")

    /** The relay address is not one this desktop will call: missing, unparseable, or not https. */
    class Misconfigured(cause: Throwable? = null) :
        RelayFailure("the relay address is not an https:// address", cause)
}

/**
 * Which relay call a [RelayFailure.Rejected] came from, for the crash report: the route as a
 * template -- no instance, record or device id -- and Cloudflare's ray id, which finds the same
 * request in the relay's own log.
 */
data class RelayCall(val method: String, val route: String, val host: String, val ray: String)

/** [url]'s path as a template: every segment that is not a plain word reads `{id}`, the query dropped. */
internal fun routeTemplate(url: String): String {
    val path = url.substringAfter("://").substringAfter('/', "").substringBefore('?')
    val segments = path.split('/').filter { it.isNotEmpty() }
    return "/" + segments.mapIndexed { i, segment ->
        when {
            i == 1 && segments[0] == "i" -> "{instance}"
            i > 0 && !segment.matches(PLAIN_WORD) -> "{id}"
            else -> segment
        }
    }.joinToString("/")
}

private val PLAIN_WORD = Regex("[a-z-]{1,24}")

/** The desktop's half of the relay protocol. */
class RelayClient(
    relayUrl: String,
    private val instanceId: String,
    private val installId: String,
    private val transport: RelayTransport = HttpRelayTransport(),
    private val clientKey: String = "",
) {
    internal val base = relayUrl.trimEnd('/') + "/i/" + instanceId

    internal val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "type"
    }

    /** Claims [instanceId] and returns the desktop token. Fails with [RelayFailure.Taken] if someone already has. */
    fun register(): String {
        val reply = call("POST", "$base/register", token = null, body = "{}")
        return decode(RegisterResponse.serializer(), reply).desktopToken
    }

    /** Enrolls a phone this desktop has approved. */
    fun enrollDevice(token: String, deviceId: String, request: EnrollRequest) {
        require(Sanitize.isId(deviceId)) { "device id" }
        val body = json.encodeToString(EnrollRequest.serializer(), request)
        call("PUT", "$base/devices/$deviceId", token, body)
    }

    fun changes(token: String, since: Long): ChangesResponse =
        decode(ChangesResponse.serializer(), call("GET", "$base/changes?since=$since", token, body = null))

    /** Replaces the relay's picture with ours, conditioned on [ifRev], the revision last seen. */
    fun putState(token: String, state: StateRequest, ifRev: Long): Long {
        val body = json.encodeToString(StateRequest.serializer(), state)
        val reply = call("PUT", "$base/state", token, body, extra = mapOf("If-Match" to ifRev.toString()))
        return decode(StateResponse.serializer(), reply).rev
    }

    /** Writes one record of the desktop's own -- a catalog part; [ifRev] as the relay last answered, 0 for new. */
    fun putRecord(token: String, record: SealedRecord, ifRev: Long): Long {
        require(Sanitize.isId(record.id)) { "record id" }
        val body = json.encodeToString(SealedRecord.serializer(), record)
        val headers = mapOf("If-Match" to ifRev.toString())
        val reply = call("PUT", "$base/records/${record.id}", token, body, extra = headers)
        return decode(StateResponse.serializer(), reply).rev
    }

    fun deleteRecord(token: String, recordId: String): Long {
        require(Sanitize.isId(recordId)) { "record id" }
        val reply = call("DELETE", "$base/records/$recordId", token, body = null)
        return decode(StateResponse.serializer(), reply).rev
    }

    fun revokeDevice(token: String, deviceId: String) {
        require(Sanitize.isId(deviceId)) { "device id" }
        call("DELETE", "$base/devices/$deviceId", token, body = null)
    }

    internal fun call(
        method: String,
        url: String,
        token: String?,
        body: String?,
        extra: Map<String, String> = emptyMap(),
    ): RelayReply {
        val headers = HashMap<String, String>(extra)
        headers["Accept"] = "application/json"
        headers["X-Install"] = installId
        if (clientKey.isNotEmpty()) headers["X-Client-Key"] = clientKey
        if (body != null) headers["Content-Type"] = "application/json"
        if (token != null) headers["Authorization"] = "Bearer $token"
        val reply = send(method, url, headers, body)
        if (reply.status in HTTP_OK_RANGE) return reply
        val relayCall = RelayCall(method, routeTemplate(url), hostOf(url), reply.ray)
        throw failureFor(reply, registering = token == null, relayCall)
    }

    private fun send(method: String, url: String, headers: Map<String, String>, body: String?): RelayReply = try {
        transport.send(method, url, headers, body)
    } catch (e: IOException) {
        throw RelayFailure.Unreachable(e)
    } catch (e: InterruptedException) {
        Thread.currentThread().interrupt()
        throw RelayFailure.Unreachable(e)
    }

    private fun <T> decode(serializer: KSerializer<T>, reply: RelayReply): T = try {
        json.decodeFromString(serializer, reply.body)
    } catch (e: IllegalArgumentException) {
        throw RelayFailure.Rejected(
            reply.status,
            "unreadable reply: ${e.message?.take(MAX_ERROR_CHARS)}",
            e,
            RelayCall("", "", "", reply.ray),
        )
    }

    private companion object {
        val HTTP_OK_RANGE = 200..299
    }
}

private const val HTTP_UNAUTHORIZED = 401
private const val HTTP_FORBIDDEN = 403
private const val HTTP_CONFLICT = 409
private const val HTTP_PRECONDITION_FAILED = 412
private const val MAX_ERROR_CHARS = 200
private const val CLIENT_KEY_ERROR = "\"client_key\""
private const val BANNED_ERROR = "\"banned\""

/** Reads the client-key reply, which may carry fields this build does not know. */
private val lenientJson = Json { ignoreUnknownKeys = true }

/** What a non-2xx reply means; [registering] because 409 is "instance id taken" only on register. */
private fun hostOf(url: String): String = url.substringAfter("://").substringBefore('/').substringBefore(':')

private fun failureFor(reply: RelayReply, registering: Boolean, call: RelayCall): RelayFailure = when (reply.status) {
    HTTP_UNAUTHORIZED ->
        if (reply.body.contains(CLIENT_KEY_ERROR)) RelayFailure.ClientKey() else RelayFailure.Unauthorized()
    HTTP_FORBIDDEN -> if (reply.body.contains(BANNED_ERROR)) RelayFailure.Banned() else RelayFailure.Unauthorized()
    HTTP_CONFLICT -> if (registering) RelayFailure.Taken() else RelayFailure.Conflict()
    HTTP_PRECONDITION_FAILED -> RelayFailure.Conflict()
    else -> RelayFailure.Rejected(reply.status, reply.body.take(MAX_ERROR_CHARS), call = call)
}

/** `GET` of the website's client-key endpoint: the key the relay currently expects. */
fun fetchClientKey(url: String, transport: RelayTransport): String? {
    val reply = try {
        transport.send("GET", url, mapOf("Accept" to "application/json"), null)
    } catch (_: IOException) {
        return null
    }
    if (reply.status !in 200..299) return null
    return try {
        val response = lenientJson.decodeFromString(ClientKeyResponse.serializer(), reply.body)
        response.clientKey.takeIf { it.isNotBlank() }
    } catch (_: IllegalArgumentException) {
        null
    }
}

@Serializable
private data class ClientKeyResponse(val clientKey: String = "")
