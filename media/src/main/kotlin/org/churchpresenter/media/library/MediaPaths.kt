package org.churchpresenter.media.library

import org.churchpresenter.settings.utils.Constants
import java.io.File

internal fun isNetworkAddress(path: String): Boolean = NETWORK_ADDRESS.containsMatchIn(path)

internal fun mediaTypeOf(path: String): String = when {
    isNetworkAddress(path) -> Constants.MEDIA_TYPE_URL
    File(path).extension.lowercase() in Constants.AUDIO_EXTENSIONS -> Constants.MEDIA_TYPE_AUDIO
    else -> Constants.MEDIA_TYPE_LOCAL
}

internal fun libraryItemOf(path: String): LibraryItem =
    LibraryItem(path, if (isNetworkAddress(path)) path else File(path).name, mediaTypeOf(path))

/** The ending a clip's name always keeps, such as `.mp4`; empty for a network address. */
internal fun LibraryItem.ending(): String =
    if (isNetworkAddress(path)) "" else File(path).extension.let { if (it.isEmpty()) "" else ".$it" }

internal fun LibraryItem.nameWithoutEnding(): String = withoutEnding(name, ending())

internal fun LibraryItem.renamed(wanted: String): LibraryItem {
    val base = withoutEnding(wanted.trim(), ending()).trim()
    return if (base.isEmpty()) this else copy(name = base + ending())
}

private fun withoutEnding(name: String, ending: String): String =
    if (ending.isNotEmpty() && name.endsWith(ending, true)) name.dropLast(ending.length) else name

internal fun isMediaFile(file: File): Boolean = file.extension.lowercase().let {
    it in Constants.AUDIO_EXTENSIONS || it in Constants.VIDEO_EXTENSIONS
}

private val NETWORK_ADDRESS = Regex("^[a-zA-Z][a-zA-Z0-9+.-]+://")
