package org.churchpresenter.songlibrary

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.churchpresenter.core.models.songs.GridView
import org.churchpresenter.core.models.songs.SaveOutcome
import org.churchpresenter.core.models.songs.SongEdits
import org.churchpresenter.core.models.songs.SongField
import org.churchpresenter.core.models.songs.SongGrid
import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.core.models.songs.SongLibrary
import org.churchpresenter.core.models.songs.SortColumn
import java.io.File
import java.util.Collections
import java.util.IdentityHashMap

/** Which columns the grid shows. The title is not among them: a row without it is unreadable. */
val OPTIONAL_COLUMNS: List<SongField> = listOf(
    SongField.NUMBER,
    SongField.SECONDARY_TITLE,
    SongField.THIRD_TITLE,
    SongField.FOURTH_TITLE,
    SongField.SONGBOOK,
    SongField.AUTHOR,
    SongField.COMPOSER,
    SongField.TUNE,
    SongField.CCLI,
)

/**
 * The columns the grid opens with switched off: a third and a fourth language are rare enough that
 * two more title columns would mostly push the ones people use off the side of the grid.
 */
val DEFAULT_HIDDEN_COLUMNS: Set<SongField> = setOf(SongField.THIRD_TITLE, SongField.FOURTH_TITLE)

/**
 * What the window is showing and what has been typed into it.
 *
 * The decisions live in `models.songs` (`:core-models`) — this holds the answers where Compose can see them,
 * and is the one place that touches the disk: everything else asks it to.
 *
 * **Everything a library-sized list makes expensive is handled here, not at the call site.** A
 * library is thousands of songs, every row of the grid reads this on every frame, and the two ways
 * that goes wrong are a `get()` that recomputes the whole library per read and a disk write on the
 * thread that draws:
 * - What the grid reads — [rows], [songbooks], [counts], [visibleColumns] — is
 *   `derivedStateOf`, so it is computed when [songs]/[view] change and cached until they do. As
 *   plain getters they filtered and sorted the entire library on **every** read, and [songbooks]
 *   was read once per visible row: a full scan and sort of the library, twenty-five times a frame.
 * - [selected] and [hiddenColumns] are sets. Membership is tested per row per frame
 *   (`song.sourceFile in selected`), and against a list that is O(n) — quadratic once "select all"
 *   has been used on a big library.
 * - Every function that touches the disk is `suspend` and does the file work under [io]. Only the
 *   load was ever off-thread; [save] wrote every changed file and then re-read the whole folder
 *   inline, which is the same seconds-long freeze the load was moved off the thread to avoid.
 */
// One function per thing the window can do to the library, which is what keeps each of them a
// couple of lines. Splitting the class would split the state they all read.
@Suppress("TooManyFunctions")
class SongLibraryState(
    private val root: File,
    private val onUsage: (usage: SongLibraryUsage, count: Int) -> Unit = { _, _ -> },
    /**
     * How long a song usually stays on screen, in seconds, or null until it has been measured.
     *
     * The app answers it from what it has timed; standalone nothing can, and the column stays
     * blank. Read once per song per load -- see [durations] -- not per row per frame.
     */
    private val typicalSeconds: (SongItem) -> Int? = { null },
) {

    private val library = SongLibrary(root)
    private var edits = SongEdits(emptyList())

    var songs by mutableStateOf<List<SongItem>>(emptyList())
        private set
    var view by mutableStateOf(GridView())
    var selected by mutableStateOf<Set<String>>(emptySet())
        private set
    var hiddenColumns by mutableStateOf(DEFAULT_HIDDEN_COLUMNS)
        private set

    /**
     * Whether the measured **Duration** column is shown. Beside [hiddenColumns] rather than in it:
     * that set is of [SongField]s, the columns a person can type into, and this one is read only.
     */
    var showDuration by mutableStateOf(true)
        private set

    /** Whether the read-only **Order** column is shown; off until asked for. */
    var showOrder by mutableStateOf(false)
        private set

    /**
     * True until the folder has been read once.
     *
     * Starts true so the first frame says "reading" rather than "this library is empty", which is
     * what an unread library and an empty one otherwise look like.
     */
    var isLoading by mutableStateOf(true)
        private set

    /**
     * True while something is being written to the folder.
     *
     * The write is off this thread now, so the window keeps drawing while it runs — which also
     * means the buttons that started it are still live. This is what turns them off, so a save is
     * not started twice over the same edits.
     */
    var isWriting by mutableStateOf(false)
        private set

    /** The song whose editor is open, by source file, or null when none is. */
    var editing by mutableStateOf<String?>(null)

    /** The song whose languages are being compared, by source file, or null when none is. */
    var comparing by mutableStateOf<String?>(null)
    var isDirty by mutableStateOf(false)
        private set
    var lastOutcome by mutableStateOf<SaveOutcome?>(null)

    /** Each song's measured length by source file, for the songs that have one. */
    val durations: Map<String, Int> by derivedStateOf {
        songs.mapNotNull { song -> typicalSeconds(song)?.let { song.sourceFile to it } }.toMap()
    }
    val rows: List<SongItem> by derivedStateOf { SongGrid.rows(songs, view) { durations[it.sourceFile] } }
    val songbooks: List<String> by derivedStateOf { library.songbooks(songs) }
    val counts: Map<String, Int> by derivedStateOf { SongGrid.countsBySongbook(songs) }

    /**
     * [OPTIONAL_COLUMNS] less the language 3 and 4 titles when no song in the library uses that
     * language: most libraries have two at most, and two empty title columns would
     * push everything else off the side of the grid.
     */
    val availableColumns: List<SongField> by derivedStateOf {
        fun used(language: Int) = songs.any { song ->
            song.extraTranslations().getOrNull(language - 2)?.isEmpty == false
        }
        OPTIONAL_COLUMNS.filter { field ->
            when (field) {
                SongField.THIRD_TITLE -> used(THIRD_LANGUAGE)
                SongField.FOURTH_TITLE -> used(FOURTH_LANGUAGE)
                else -> true
            }
        }
    }

    /** What the grid draws, left to right: the number first when it is shown, then the title, then the rest. */
    val visibleColumns: List<SongField> by derivedStateOf {
        val (number, rest) = availableColumns.filterNot { it in hiddenColumns }.partition { it == SongField.NUMBER }
        number + SongField.TITLE + rest
    }

    /** What is wrong with each song's languages, by source file, for the songs that have anything. */
    val translationProblems: Map<String, TranslationProblems> by derivedStateOf {
        songs.mapNotNull { song ->
            problemsFor(song).takeUnless { it.isEmpty }?.let { song.sourceFile to it }
        }.toMap()
    }

    /**
     * Each song's [TranslationProblems], by the song instance. Comparing a song's languages runs a
     * handful of regexes per line, so the whole library is worked out on the IO thread as it loads
     * ([primeProblems]); after that an edit replaces one song and costs one comparison, instead of
     * the first row drawn after the edit working the whole library out on the event thread.
     */
    private val problemCache: MutableMap<SongItem, TranslationProblems> =
        Collections.synchronizedMap(IdentityHashMap())

    private fun problemsFor(song: SongItem): TranslationProblems =
        problemCache[song] ?: TranslationComparison.problemsOf(song).also { problemCache[song] = it }

    private fun primeProblems(loaded: List<SongItem>) {
        problemCache.clear()
        loaded.forEach { problemsFor(it) }
    }
    val changedCount: Int get() = edits.changed.size

    /**
     * Reads the folder, with the disk work off the caller's thread.
     *
     * [SongLibrary.load] walks the folder and parses every file in it, which on a real library is
     * seconds. Run from a `LaunchedEffect` that is the composition's own dispatcher, so the window
     * did not appear until it had finished: clicking Song Library Manager did nothing for five
     * seconds and then showed a full grid. Now the window opens immediately and shows that it is
     * reading.
     */
    suspend fun reloadAsync(io: CoroutineDispatcher = Dispatchers.IO) {
        isLoading = true
        try {
            adopt(withContext(io) { library.load().also(::primeProblems) })
        } finally {
            isLoading = false
        }
    }

    private fun adopt(loaded: List<SongItem>) {
        edits = SongEdits(loaded)
        refresh()
        selected = emptySet()
        isLoading = false
    }

    fun edit(sourceFile: String, field: SongField, value: String) {
        edits.edit(sourceFile, field, value)
        refresh()
    }

    fun bulkEdit(fields: Map<SongField, String>) {
        onUsage(SongLibraryUsage.BULK_EDIT, 1)
        editAll(fields)
    }

    fun editAll(fields: Map<SongField, String>) {
        edits.editAll(selected.toList(), fields)
        refresh()
    }

    fun songOf(sourceFile: String): SongItem? = songs.firstOrNull { it.sourceFile == sourceFile }

    fun replace(song: SongItem) {
        edits.replace(song)
        refresh()
    }

    // ── Selection ─────────────────────────────────────────────────────────────

    fun toggle(sourceFile: String) {
        selected = if (sourceFile in selected) selected - sourceFile else selected + sourceFile
    }

    fun toggleAll() {
        val visible = rows.map { it.sourceFile }
        selected = if (visible.all { it in selected }) selected - visible.toSet() else selected + visible
    }

    fun clearSelection() {
        selected = emptySet()
    }

    // ── Columns ───────────────────────────────────────────────────────────────

    fun toggleColumn(field: SongField) {
        hiddenColumns = if (field in hiddenColumns) hiddenColumns - field else hiddenColumns + field
    }

    fun toggleDuration() {
        showDuration = !showDuration
    }

    fun toggleOrder() {
        showOrder = !showOrder
    }

    fun showAllColumns() {
        hiddenColumns = emptySet()
        showDuration = true
        showOrder = true
    }

    // ── Sorting ───────────────────────────────────────────────────────────────

    /** Clicking a header sorts by it, and clicking the one already sorted turns it around. */
    fun sortBy(column: SortColumn) {
        view = if (view.sortBy == column) {
            view.copy(ascending = !view.ascending)
        } else {
            view.copy(sortBy = column, ascending = true)
        }
    }

    // ── What writes ───────────────────────────────────────────────────────────

    suspend fun save(io: CoroutineDispatcher = Dispatchers.IO): SaveOutcome = writing {
        val original = edits.snapshot()
        val edited = edits.songs
        val outcome = withContext(io) { library.save(original, edited) }
        if (outcome.errors.isEmpty()) edits.markSaved()
        if (outcome.saved > 0) onUsage(SongLibraryUsage.SONGS_SAVED, outcome.saved)
        // A rename moves the file the edits are keyed on, so what is on screen has to be re-read.
        adopt(withContext(io) { library.load().also(::primeProblems) })
        lastOutcome = outcome
        outcome
    }

    fun revert() {
        edits.revert()
        refresh()
    }

    /**
     * True when the library has a folder to write into, and so when anything here may be attempted.
     *
     * The window can be opened before a songs folder has ever been chosen. It reads an empty
     * library and looks ordinary, and every write then aims at the filesystem root — see
     * [SongLibrary.isConfigured].
     */
    val canWrite: Boolean get() = library.isConfigured

    suspend fun newSong(titleForNew: String, io: CoroutineDispatcher = Dispatchers.IO) = writing {
        // Refused rather than attempted: with no folder set the write aims at the filesystem root,
        // which most machines reject and a few — a container running as root — would accept,
        // scattering songs where nobody will look for them.
        if (!canWrite) {
            lastOutcome = SaveOutcome(0, listOf(titleForNew))
            return@writing
        }
        val blank = edits.blank(root, view.songbook.orEmpty(), titleForNew)
        // Reported rather than thrown: this runs in a coroutine started from a click handler, so an
        // exception here is uncaught and fatal, and a folder that cannot be written to is the
        // operator's environment rather than a defect. The header already shows `lastOutcome`.
        runCatching { withContext(io) { library.writeNew(blank) } }
            .onSuccess {
                edits.add(it)
                lastOutcome = null
            }
            .onFailure {
                lastOutcome = SaveOutcome(0, listOf("${blank.title}: ${it.message ?: it::class.simpleName}"))
            }
        refresh()
    }

    suspend fun deleteSelected(io: CoroutineDispatcher = Dispatchers.IO): SaveOutcome =
        delete(selectedSongs(), io)

    suspend fun delete(
        songs: List<SongItem>,
        io: CoroutineDispatcher = Dispatchers.IO,
    ): SaveOutcome = writing {
        val outcome = withContext(io) { library.delete(songs) }
        if (outcome.saved > 0) onUsage(SongLibraryUsage.SONGS_DELETED, outcome.saved)
        edits.remove(songs.map { it.sourceFile })
        selected = selected - songs.map { it.sourceFile }.toSet()
        refresh()
        lastOutcome = outcome
        outcome
    }

    suspend fun createSongbook(
        name: String,
        assignSelected: Boolean,
        io: CoroutineDispatcher = Dispatchers.IO,
    ): Boolean = writing {
        if (!withContext(io) { library.createSongbook(name) }) return@writing false
        onUsage(SongLibraryUsage.SONGBOOK_CREATED, 1)
        if (assignSelected) editAll(mapOf(SongField.SONGBOOK to name))
        true
    }

    fun selectedSongs(): List<SongItem> = songs.filter { it.sourceFile in selected }

    /** Runs [block] with [isWriting] raised, so the buttons that start a write stay off until it ends. */
    private suspend fun <T> writing(block: suspend () -> T): T {
        isWriting = true
        return try {
            block()
        } finally {
            isWriting = false
        }
    }

    private fun refresh() {
        songs = edits.songs
        isDirty = edits.isDirty
    }
}

private const val THIRD_LANGUAGE = 3
private const val FOURTH_LANGUAGE = 4

enum class SongLibraryUsage { SONGS_SAVED, BULK_EDIT, SONGBOOK_CREATED, SONGS_DELETED }
