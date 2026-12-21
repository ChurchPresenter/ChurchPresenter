package org.churchpresenter.converter.viewmodel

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
import org.churchpresenter.converter.ui.ConvertState
import org.churchpresenter.converter.ui.RenameEntry
import org.churchpresenter.converter.ui.buildRenamePreview
import java.io.File
import java.io.IOException

/** A built rename preview with the lookups the rows need, so drawing a row never touches the disk. */
class RenamePreview(
    val entries: List<RenameEntry>,
    /** For each file, the other files in its folder that would be renamed to the same name. */
    val sameName: Map<File, List<File>>,
    /** Canonical path of each previewed file: the key the delete marks use. */
    val canonical: Map<File, String>,
)

/**
 * The state and file work behind the Bulk Rename tab: the folder and options, the rename preview, the run
 * log and the files marked for deletion. Building the preview (a folder walk that may read every song),
 * renaming and deleting all run on [io], never on the event thread, and a newer preview replaces an older
 * one that is still being built.
 *
 * @param scope owns every launched job; cancelling it stops them.
 * @param io the dispatcher the file work runs on.
 * @param build builds the rename entries for a folder and options; replaceable for tests.
 */
@Stable
class BulkRenameViewModel(
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val build: (File, Boolean, Boolean, String) -> List<RenameEntry> = { dir, strip, verse, case ->
        buildRenamePreview(dir, strip, verse, case)
    },
) {
    var directory by mutableStateOf<File?>(null)
        private set
    var stripNumbers by mutableStateOf(true)
        private set
    var renameToFirstVerse by mutableStateOf(false)
        private set
    var caseOption by mutableStateOf("None")
        private set
    var state by mutableStateOf(ConvertState.SELECT)
        private set
    var preview by mutableStateOf(EMPTY_PREVIEW)
        private set
    var log by mutableStateOf<List<String>>(emptyList())
        private set
    var markedForDelete by mutableStateOf<Set<String>>(emptySet())
        private set

    /** True while a preview is being built. */
    var loading by mutableStateOf(false)
        private set

    private var previewJob: Job? = null

    /** Picks [dir] and drops every earlier result. */
    fun chooseFolder(dir: File) {
        previewJob?.cancel()
        directory = dir
        state = ConvertState.SELECT
        preview = EMPTY_PREVIEW
        log = emptyList()
        loading = false
    }

    /** Changes the rename options -- leave one out to keep it -- and a showing preview follows. */
    fun setOptions(
        stripNumbers: Boolean = this.stripNumbers,
        renameToFirstVerse: Boolean = this.renameToFirstVerse,
        caseOption: String = this.caseOption,
    ) {
        this.stripNumbers = stripNumbers
        this.renameToFirstVerse = renameToFirstVerse
        this.caseOption = caseOption
        refreshIfPreviewing()
    }

    /** Builds the preview for the chosen folder and shows it. */
    fun runPreview() {
        val dir = directory ?: return
        loadPreview(dir) { state = ConvertState.PREVIEW }
    }

    /** Leaves the preview. */
    fun back() {
        previewJob?.cancel()
        loading = false
        state = ConvertState.SELECT
        preview = EMPTY_PREVIEW
    }

    /** Forgets the folder's results after a finished run. */
    fun startOver() {
        state = ConvertState.SELECT
        preview = EMPTY_PREVIEW
        log = emptyList()
    }

    /** Marks or unmarks the file at [canonicalPath] for deletion. */
    fun toggleMarked(canonicalPath: String) {
        markedForDelete =
            if (canonicalPath in markedForDelete) markedForDelete - canonicalPath else markedForDelete + canonicalPath
    }

    /** Renames every entry whose name changes, off the event thread, and logs each outcome. */
    fun runRename() {
        val todo = preview.entries.filter { it.file.name != it.newName }
        state = ConvertState.CONVERTING
        scope.launch {
            log = withContext(io) { todo.map(::renameOne) }
            state = ConvertState.DONE
        }
    }

    /** Deletes the marked files off the event thread, then rebuilds the preview. */
    fun deleteMarked() {
        val paths = markedForDelete
        val dir = directory ?: return
        scope.launch {
            withContext(io) { paths.forEach { File(it).delete() } }
            markedForDelete = emptySet()
            loadPreview(dir) {}
        }
    }

    private fun refreshIfPreviewing() {
        val dir = directory ?: return
        if (state == ConvertState.PREVIEW) loadPreview(dir) {}
    }

    private fun loadPreview(dir: File, onLoaded: () -> Unit) {
        previewJob?.cancel()
        val strip = stripNumbers
        val verse = renameToFirstVerse
        val case = caseOption
        loading = true
        previewJob = scope.launch {
            val built = withContext(io) { toPreview(build(dir, strip, verse, case)) }
            preview = built
            loading = false
            onLoaded()
        }
    }

    private companion object {
        val EMPTY_PREVIEW = RenamePreview(emptyList(), emptyMap(), emptyMap())
    }
}

/** Looks up what the rows need once, so drawing them does no file-system calls. */
internal fun toPreview(entries: List<RenameEntry>): RenamePreview {
    val folders = entries.associate { it.file to it.file.parentFile.canonicalPath }
    val sameName = entries.associate { entry ->
        entry.file to entries.filter { other ->
            other.file !== entry.file &&
                other.newName.equals(entry.newName, ignoreCase = true) &&
                folders[other.file] == folders[entry.file]
        }.map { it.file }
    }
    return RenamePreview(entries, sameName, entries.associate { it.file to it.file.canonicalPath })
}

/** Renames one entry and returns its log line. A case-only change goes through a temp name (Windows). */
internal fun renameOne(entry: RenameEntry): String = try {
    val target = File(entry.file.parentFile, entry.newName)
    if (entry.newName.equals(entry.file.name, ignoreCase = true)) {
        val temp = File(entry.file.parentFile, entry.file.name + ".tmp_rename")
        entry.file.renameTo(temp)
        temp.renameTo(target)
        "OK: ${entry.file.name} → ${entry.newName}"
    } else if (target.exists()) {
        "SKIP: ${entry.file.name} → ${entry.newName} (target exists)"
    } else {
        entry.file.renameTo(target)
        "OK: ${entry.file.name} → ${entry.newName}"
    }
} catch (e: IOException) {
    "ERROR: ${entry.file.name} - ${e.message}"
} catch (e: SecurityException) {
    "ERROR: ${entry.file.name} - ${e.message}"
}
