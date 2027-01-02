package org.churchpresenter.media.library

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.churchpresenter.media.utils.MediaProbe
import org.churchpresenter.media.utils.probeMedia

/** What a library that has never been saved starts with. */
internal class LibrarySeed(
    val categories: List<String>,
    val paths: List<String>,
    val favorites: Set<String>,
)

@Stable
internal class MediaLibraryViewModel(
    private val scope: CoroutineScope,
    private val store: MediaLibraryStore = MediaLibraryStore(),
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val probe: (String) -> MediaProbe = { probeMedia(it) },
) {
    var document by mutableStateOf(LibraryDocument())
        private set
    var ready by mutableStateOf(false)
        private set
    val browsing = LibraryBrowsing()

    fun open(seed: LibrarySeed) {
        scope.launch {
            val saved = withContext(io) { store.load() }
            document = saved ?: LibraryDocument(
                categories = seed.categories,
                items = seed.paths.distinct().map { libraryItemOf(it).copy(favorite = it in seed.favorites) },
            )
            ready = true
            if (saved == null) store.save(document)
            fillLengths()
        }
    }

    private suspend fun fillLengths() {
        document.items.filter { it.seconds == null && !isNetworkAddress(it.path) }.forEach { item ->
            val seconds = withContext(io) { probe(item.path).seconds }
            if (seconds != null) change { it.changing(setOf(item.path)) { found -> found.copy(seconds = seconds) } }
        }
    }

    fun import(items: List<LibraryItem>) {
        change { it.withNew(items) }
        // An import confirmed before its files were measured.
        scope.launch { fillLengths() }
    }

    fun renameCategory(old: String, name: String) {
        change { it.renamingCategory(old, name) }
        if (browsing.filter == LibraryFilter.Category(old)) browsing.filter = LibraryFilter.Category(name.trim())
    }

    fun setCategory(paths: Set<String>, category: String?) = change {
        it.changing(paths) { item -> item.copy(category = category) }
    }

    fun toggleFavorite(path: String) = change {
        it.changing(setOf(path)) { item -> item.copy(favorite = !item.favorite) }
    }

    fun rename(path: String, name: String) = change {
        it.changing(setOf(path)) { item -> item.renamed(name) }
    }

    fun remove(path: String) = change { document ->
        document.copy(items = document.items.filter { it.path != path })
    }

    fun setTileWidth(width: Int) = change { it.copy(tileWidth = width) }

    fun change(change: (LibraryDocument) -> LibraryDocument) {
        val changed = change(document)
        if (!ready || changed == document) return
        document = changed
        store.save(changed)
    }
}
