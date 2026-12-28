package org.churchpresenter.server

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.contentCharset
import io.ktor.server.request.receiveStream
import io.ktor.server.response.respond
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.io.OutputStream

internal const val BYTES_PER_MB = 1024 * 1024

/** The largest body of an upload sent as a base64 data URI in JSON: a deck or a picture. */
internal const val MAX_INLINE_UPLOAD_BYTES = 200 * BYTES_PER_MB

/** The limit in force; a variable so a test does not have to send 200 MB. */
@Volatile
internal var maxInlineUploadBytes: Int = MAX_INLINE_UPLOAD_BYTES

private const val COPY_BUFFER_BYTES = 1024 * 1024

/** Answers `413`, naming the limit. */
internal suspend fun ApplicationCall.respondTooLarge(maxBytes: Long) {
    respond(HttpStatusCode.PayloadTooLarge, """{"error":"file too large (max ${maxBytes / BYTES_PER_MB} MB)"}""")
}

/** Whether the request says, before any of it is read, that it is longer than [maxBytes]. */
internal fun ApplicationCall.declaresMoreThan(maxBytes: Long): Boolean =
    (request.headers["Content-Length"]?.toLongOrNull() ?: 0L) > maxBytes

/**
 * Copies to [out] until this stream ends, and answers the number of bytes written; null as soon as
 * there are more than [maxBytes], with nothing past the limit written.
 */
internal fun InputStream.copyWithin(out: OutputStream, maxBytes: Long): Long? {
    val buffer = ByteArray(COPY_BUFFER_BYTES)
    var written = 0L
    while (true) {
        val read = read(buffer)
        if (read < 0) return written
        if (written + read > maxBytes) return null
        out.write(buffer, 0, read)
        written += read
    }
}

/**
 * An upload's JSON body, or null once `413` has been answered. The limit is held against the bytes
 * read, so a request that declares no length, or the wrong one, is stopped at it too.
 */
internal suspend fun ApplicationCall.receiveUploadBody(maxBytes: Int): String? {
    val bytes = if (declaresMoreThan(maxBytes.toLong())) {
        null
    } else {
        withContext(Dispatchers.IO) { receiveStream().use { it.readNBytes(maxBytes + 1) } }
    }
    if (bytes == null || bytes.size > maxBytes) {
        respondTooLarge(maxBytes.toLong())
        return null
    }
    return String(bytes, request.contentCharset() ?: Charsets.UTF_8)
}

/**
 * Streams the body into [file] with a fixed buffer, and answers the number of bytes written. One
 * longer than [maxBytes] is answered `413`, its partial file is removed and null is returned.
 */
internal suspend fun ApplicationCall.receiveIntoFile(file: File, maxBytes: Long): Long? {
    val written = withContext(Dispatchers.IO) {
        receiveStream().use { input -> file.outputStream().use { out -> input.copyWithin(out, maxBytes) } }
            .also { if (it == null) file.delete() }
    }
    if (written == null) respondTooLarge(maxBytes)
    return written
}
