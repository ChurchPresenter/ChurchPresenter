package org.churchpresenter.media.library

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.churchpresenter.media.utils.MediaProbe
import org.churchpresenter.media.utils.probeMedia
import java.io.File

internal data class ImportEntry(
    val item: LibraryItem,
    val hasSound: Boolean? = null,
    val suggested: Boolean = false,
    val chosen: Boolean = false,
)

/** The files waiting in the import window, each with the category it will be filed under. */
@Stable
internal class MediaImport(
    private val scope: CoroutineScope,
    private val names: SuggestedCategories,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val probe: (String) -> MediaProbe = { probeMedia(it) },
) {
    var entries by mutableStateOf(emptyList<ImportEntry>())
        private set

    private var adding = Job()

    /** Adds what [found] holds: media files, folders of them, and network addresses. */
    fun add(found: List<String>, known: Set<String>, categories: List<String>) {
        scope.launch(adding) {
            val paths = withContext(io) { found.flatMap(::mediaUnder) }
            val waiting = entries.mapTo(HashSet()) { it.item.path }
            val fresh = paths.filter { it !in known && waiting.add(it) }
            entries = entries + fresh.map { ImportEntry(libraryItemOf(it)).suggesting(categories) }
            fresh.filterNot(::isNetworkAddress).forEach { path ->
                val facts = withContext(io) { probe(path) }
                change(path) {
                    it.copy(item = it.item.copy(seconds = facts.seconds), hasSound = facts.hasSound)
                        .suggesting(categories)
                }
            }
        }
    }

    fun setCategory(path: String, category: String?) =
        change(path) { it.copy(item = it.item.copy(category = category), suggested = false, chosen = true) }

    fun setAllCategories(category: String?) {
        entries = entries.map {
            it.copy(item = it.item.copy(category = category), suggested = false, chosen = true)
        }
    }

    /** Empties the window, and stops what was still being added to it. */
    fun clear() {
        adding.cancel()
        adding = Job()
        entries = emptyList()
    }

    private fun change(path: String, change: (ImportEntry) -> ImportEntry) {
        entries = entries.map { if (it.item.path == path) change(it) else it }
    }

    private fun ImportEntry.suggesting(categories: List<String>): ImportEntry {
        if (chosen) return this
        val category = suggestCategory(item.path, item.seconds, hasSound, categories, names)
        return copy(item = item.copy(category = category), suggested = category != null)
    }
}

private fun mediaUnder(path: String): List<String> {
    if (isNetworkAddress(path)) return listOf(path)
    return File(path).walkTopDown().maxDepth(FOLDER_DEPTH)
        .filter { it.isFile && !it.isHidden && isMediaFile(it) }
        .map { it.absolutePath }.sorted().toList()
}

private const val FOLDER_DEPTH = 4
