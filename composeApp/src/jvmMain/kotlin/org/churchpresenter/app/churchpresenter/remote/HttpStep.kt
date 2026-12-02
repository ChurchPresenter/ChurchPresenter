package org.churchpresenter.app.churchpresenter.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.churchpresenter.showcontrol.Action
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

/** Sends [action]'s request off the event thread and returns its status code. */
internal suspend fun sendHttp(action: Action.HttpRequest): Int = withContext(Dispatchers.IO) {
    httpClient.send(httpRequestOf(action), HttpResponse.BodyHandlers.discarding()).statusCode()
}

/** The request [action] describes: its method, and its body when the method carries one. */
internal fun httpRequestOf(action: Action.HttpRequest): HttpRequest {
    val method = action.method.trim().uppercase().ifEmpty { "GET" }
    val body = if (method == "GET" || action.body.isEmpty()) {
        HttpRequest.BodyPublishers.noBody()
    } else {
        HttpRequest.BodyPublishers.ofString(action.body)
    }
    val builder = HttpRequest.newBuilder(URI.create(action.url.trim()))
        .timeout(HTTP_TIMEOUT)
        .method(method, body)
    if (action.body.trimStart().startsWith("{") || action.body.trimStart().startsWith("[")) {
        builder.header("Content-Type", "application/json")
    }
    return builder.build()
}

private val HTTP_TIMEOUT: Duration = Duration.ofSeconds(10)

private val httpClient: HttpClient by lazy {
    HttpClient.newBuilder().connectTimeout(HTTP_TIMEOUT).followRedirects(HttpClient.Redirect.NORMAL).build()
}
