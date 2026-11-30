package org.churchpresenter.server

import io.ktor.http.ContentType

private const val FIRST_PRINTABLE_CHAR = 0x20

/**
 * Small pure helpers used by `CompanionServer` and its route groups. None of them read server
 * state, so they live here rather than as members.
 */
internal fun jsonEscape(s: String): String = buildString {
    for (c in s) {
        when {
            c == '\\' -> append("\\\\")
            c == '"' -> append("\\\"")
            c == '\n' -> append("\\n")
            c == '\r' -> append("\\r")
            c == '\t' -> append("\\t")
            c.code < FIRST_PRINTABLE_CHAR -> append("\\u%04x".format(c.code))
            else -> append(c)
        }
    }
}

internal fun contentTypeForExtension(ext: String): ContentType = when (ext.lowercase()) {
    "jpg", "jpeg" -> ContentType.Image.JPEG
    "png"         -> ContentType.Image.PNG
    "gif"         -> ContentType.Image.GIF
    "webp"        -> ContentType.parse("image/webp")
    "bmp"         -> ContentType.parse("image/bmp")
    "heic", "heif" -> ContentType.parse("image/heic")
    else          -> ContentType.Image.JPEG
}
