package org.churchpresenter.converter.viewmodel

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.churchpresenter.converter.library.DuplicateFinder
import org.churchpresenter.converter.library.SongAliases
import java.io.File

/**
 * The state and file work behind the Song Alias tab: the picked folder, the pattern, what was scanned and
 * what applying the pattern would change. The folder is read once when picked; typing the pattern only
 * recomputes the new aliases. Scanning and writing run on [io], never on the event thread.
 *
 * @param scope owns the scan and write jobs; cancelling it stops them.
 * @param io the dispatcher the file work runs on.
 */
@Stable
class SongAliasViewModel(
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    var directory by mutableStateOf<File?>(null)
        private set
    var pattern by mutableStateOf("")
        private set
    var working by mutableStateOf(false)
        private set
    var result by mutableStateOf<String?>(null)
        private set
    private var scanned by mutableStateOf<List<SongAliases.Entry>>(emptyList())

    /** Every scanned song with the alias [pattern] would give it. */
    val entries: List<SongAliases.Entry>
        get() = scanned.map { entry ->
            entry.copy(newAlias = entry.number.takeIf { it.isNotEmpty() }?.let { SongAliases.aliasFor(pattern, it) })
        }

    /** The entries whose alias would actually change. */
    val changing: List<SongAliases.Entry> get() = entries.filter { it.changes }

    /** Picks [dir] and scans it. */
    fun chooseFolder(dir: File) {
        directory = dir
        result = null
        rescan(dir)
    }

    /** Sets the pattern and clears the last result. */
    fun updatePattern(value: String) {
        pattern = value
        result = null
    }

    /**
     * Writes the new aliases, reports how many were written with [done] (written, failed), then scans again.
     */
    fun apply(done: (written: Int, failed: Int) -> String) {
        val dir = directory ?: return
        val toWrite = changing
        working = true
        scope.launch {
            val failed = withContext(io) { writeAliases(toWrite) }
            result = done(toWrite.size - failed, failed)
            working = false
            rescan(dir)
        }
    }

    private fun rescan(dir: File) {
        working = true
        scope.launch {
            scanned = withContext(io) { SongAliases.preview(dir, "", DuplicateFinder::readFileWithFallback) }
            working = false
        }
    }
}

/** Writes each entry's new alias into its file; returns how many could not be written. */
internal fun writeAliases(entries: List<SongAliases.Entry>): Int = entries.count { entry ->
    runCatching {
        val content = DuplicateFinder.readFileWithFallback(entry.file)
        entry.file.writeText(SongAliases.withAlias(content, entry.newAlias.orEmpty()))
    }.isFailure
}
