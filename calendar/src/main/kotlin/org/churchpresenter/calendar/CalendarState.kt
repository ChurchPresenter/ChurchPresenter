package org.churchpresenter.calendar
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.churchpresenter.calendar.model.CalendarDocument
import org.churchpresenter.calendar.model.addingService
import org.churchpresenter.calendar.model.editingService
import org.churchpresenter.calendar.model.idsToDelete
import org.churchpresenter.calendar.model.deletingService
import org.churchpresenter.calendar.model.copyingService
import org.churchpresenter.calendar.model.savingTemplate
import org.churchpresenter.calendar.model.TemplateParts
import org.churchpresenter.calendar.model.layingOutTimes
import org.churchpresenter.calendar.model.settingCueEnabled
import org.churchpresenter.calendar.model.settingArmed
import org.churchpresenter.calendar.model.addingRows
import org.churchpresenter.calendar.model.replacingRow
import org.churchpresenter.calendar.model.correctingRow
import org.churchpresenter.calendar.model.removingRow
import org.churchpresenter.calendar.model.movingRow
import org.churchpresenter.calendar.model.settingPlannedSeconds
import org.churchpresenter.calendar.model.settingRowTiming
import org.churchpresenter.calendar.model.addingSection
import org.churchpresenter.calendar.model.settingSectionColor
import org.churchpresenter.calendar.model.renamingSection
import org.churchpresenter.calendar.model.removingSection
import org.churchpresenter.calendar.model.CalendarPreferences
import org.churchpresenter.calendar.model.ItemPreset
import org.churchpresenter.calendar.model.PresetDocument
import org.churchpresenter.calendar.model.PlannedService
import org.churchpresenter.calendar.model.PreflightProblem
import org.churchpresenter.calendar.model.preflight
import org.churchpresenter.calendar.model.typedBookNames
import org.churchpresenter.calendar.model.ServiceKind
import org.churchpresenter.calendar.model.ServiceRepeat
import org.churchpresenter.calendar.model.withCuesAsRows
import org.churchpresenter.calendar.model.parseStoredDate
import org.churchpresenter.calendar.model.stampingChanged
import org.churchpresenter.calendar.model.storedDate
import org.churchpresenter.calendar.model.ServiceTemplate
import org.churchpresenter.calendar.model.withUniqueRowIds
import org.churchpresenter.core.models.schedule.RowTiming
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.core.models.songs.SongLibrary
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
/**
 * What the planner is showing, and the only thing that writes [CalendarStore].
 *
 * The decisions live in `model/` as plain functions — this holds the answers where Compose can see
 * them. Two things it does differently from [org.churchpresenter.songlibrary.SongLibraryState], and
 * both are deliberate:
 *
 * - **Every mutation saves immediately.** A calendar is a few kilobytes and the store is atomic
 *   with three backups behind it, so there is no reason to hold a dirty document in memory and a
 *   very good reason not to: this window is opened mid-week, edited, and left open, and an app that
 *   is killed on the Sunday must not lose the Thursday's planning.
 * - **The song list is read once and cached.** The picker searches it on every keystroke; a library
 *   is thousands of songs and re-reading the folder per search is the same mistake `SongLibraryState`
 *   documents in its own header.
 */
// One function per thing the planner can do to a service. Splitting the class would split the
// document they all read and write.
@Suppress("TooManyFunctions")
class CalendarState(
    private val store: CalendarStore,
    private val songFolder: File?,
    private val today: LocalDate = LocalDate.now(),
    private val presetStore: PresetStore? = null,
    /** Where an edit's timestamp comes from; a test pins it so a merge can be reasoned about. */
    private val now: () -> Instant = { Instant.now() },
    /**
     * Called after every save, on the store's writer thread once the file is written, so a watcher
     * can tell this window's own write from another machine's — see [CalendarFileWatcher].
     */
    private val onSaved: () -> Unit = {},
) {
    var document by mutableStateOf(CalendarDocument())
        private set

    /** Where [document] came from, so the window can say it was recovered. Cleared once acknowledged. */
    var source by mutableStateOf(CalendarSource.NEW)
        private set
    var visibleMonth by mutableStateOf(YearMonth.from(today))
        private set
    var selectedDate by mutableStateOf(today)
        private set

    /** Which of [servicesOnSelectedDate] is open below the grid. Null when the day is empty. */
    var selectedServiceId by mutableStateOf<String?>(null)
        private set
    var songs by mutableStateOf<List<SongItem>>(emptyList())
        private set
    var songsLoaded by mutableStateOf(false)
        private set

    /** The items saved with **Save preset** from the app's tabs, newest first. */
    var presets by mutableStateOf<List<ItemPreset>>(emptyList())
        private set

    /** `presets.json` as last read, so another machine's copy can be merged against it. */
    private var presetDocument = PresetDocument()

    /** The primary Bible's books, as the host supplies them. Read once — see [loadBibleBooks]. */
    var bibleBooks by mutableStateOf<List<CalendarBibleBook>>(emptyList())
        private set

    /**
     * What each row of the open service has actually taken on screen, by row id -- the host's
     * measured length, fetched by [measureService] and shown where it differs from the plan.
     */
    var measuredSeconds by mutableStateOf<Map<String, Int>>(emptyMap())
        private set

    /** The open service's rows that will not go on screen on the day, by row id -- see [checkService]. */
    var preflight by mutableStateOf<Map<String, PreflightProblem>>(emptyMap())
        private set

    /** Recomputed when the document or the selection changes, not on every read — the run of show
     *  reads this once per row per frame. */
    private val servicesOnDay by derivedStateOf {
        document.servicesOn(storedDate(selectedDate))
    }
    val servicesOnSelectedDate: List<PlannedService> get() = servicesOnDay

    /** The service whose run of show is showing, or null when the day has none. */
    val selectedService: PlannedService?
        get() = selectedServiceId?.let { id -> servicesOnDay.firstOrNull { it.id == id } }
            ?: servicesOnDay.firstOrNull()
    private val plannedDaySet by derivedStateOf { document.plannedDates() }
    fun hasServices(date: LocalDate): Boolean = storedDate(date) in plannedDaySet
    fun servicesOn(date: LocalDate): List<PlannedService> = document.servicesOn(storedDate(date))
    // ── Loading ───────────────────────────────────────────────────────────────
    /** Reads the calendar. Off the composing thread: the file is small, but the folder may not be local. */
    suspend fun loadAsync(io: CoroutineDispatcher = Dispatchers.IO) {
        val loaded = withContext(io) { store.load() }
        // Before anything renders: the run of show keys its rows by id, and a file on disk cannot
        // promise those are unique. See withUniqueRowIds.
        document = loaded.document.withCuesAsRows().withUniqueRowIds()
        source = loaded.source
        reloadPresets(io)
    }

    /**
     * Re-reads `presets.json`. Called on load and whenever the window comes back to the front —
     * the tabs write presets while this window is open, and it has no other way to hear of them.
     */
    suspend fun reloadPresets(io: CoroutineDispatcher = Dispatchers.IO) {
        val store = presetStore ?: return
        showPresets(withContext(io) { store.load() })
    }

    /**
     * Another machine wrote `presets.json`: what it holds is merged with what was last read here,
     * preset by preset, and written back only if the merge added something — the same shape as
     * [reloadMerging], in [PresetStore.reloadMerging].
     */
    suspend fun reloadPresetsMerging(io: CoroutineDispatcher = Dispatchers.IO) {
        val store = presetStore ?: return
        val known = presetDocument
        showPresets(withContext(io) { store.reloadMerging(known) })
    }

    private fun showPresets(document: PresetDocument) {
        presetDocument = document
        presets = document.presets.sortedWith(compareByDescending<ItemPreset> { it.savedAt }.thenBy { it.id })
    }

    fun deletePreset(id: String) {
        val store = presetStore ?: return
        runCatching { store.remove(id) }
        presetDocument = presetDocument.withoutPreset(id, now())
        presets = presets.filterNot { it.id == id }
    }

    /** Reads the song folder for the add-item picker. Thousands of files — never on the UI thread. */
    suspend fun loadSongsAsync(io: CoroutineDispatcher = Dispatchers.IO) {
        val folder = songFolder
        if (folder == null) {
            songsLoaded = true
            return
        }
        songs = withContext(io) { runCatching { SongLibrary(folder).load() }.getOrDefault(emptyList()) }
        songsLoaded = true
    }
    /**
     * Takes the host's book list once.
     *
     * Once, because building it walks every chapter of every book to count verses — cheap, but not
     * something to repeat on each recomposition of the picker.
     */
    /** Asks [measure] what every row of [service] has taken on screen, and keeps the answers. */
    suspend fun measureService(service: PlannedService, measure: suspend (ScheduleItem) -> Int?) {
        measuredSeconds = service.contentItems().mapNotNull { row -> measure(row)?.let { row.id to it } }.toMap()
    }

    /**
     * Checks every row of [service] against the disk, the song library and the primary Bible --
     * see [preflight]. Off the composing thread, as it touches the file system.
     */
    suspend fun checkService(
        service: PlannedService,
        resolveBook: suspend (name: String) -> Int? = { null },
        io: CoroutineDispatcher = Dispatchers.IO,
    ) {
        val songsNow = songs
        val booksNow = bibleBooks
        // Resolved up front, once per distinct name: the resolver suspends, and the check itself
        // is a plain function that must not.
        val resolved = typedBookNames(service.items).associateWith { resolveBook(it) }
        preflight = withContext(io) { preflight(service.items, songsNow, booksNow, resolveBook = { resolved[it] }) }
    }

    fun loadBibleBooks(books: List<CalendarBibleBook>) {
        if (bibleBooks.isEmpty()) bibleBooks = books
    }

    /** Dismisses the "recovered from a backup" note once the user has seen it. */
    fun acknowledgeSource() {
        source = CalendarSource.FILE
    }

    // ── Navigation ────────────────────────────────────────────────────────────
    fun showMonth(month: YearMonth) {
        visibleMonth = month
    }
    fun showPreviousMonth() = showMonth(visibleMonth.minusMonths(1))
    fun showNextMonth() = showMonth(visibleMonth.plusMonths(1))
    fun goToToday() {
        visibleMonth = YearMonth.from(today)
        select(today)
    }
    fun select(date: LocalDate) {
        selectedDate = date
        if (YearMonth.from(date) != visibleMonth) visibleMonth = YearMonth.from(date)
        // The previous day's selection would otherwise stick and show nothing.
        selectedServiceId = document.servicesOn(storedDate(date)).firstOrNull()?.id
    }
    fun selectService(id: String) {
        selectedServiceId = id
    }
    // ── Services ──────────────────────────────────────────────────────────────
    /** Every service planned in the month currently on screen, for the window's header count. */
    fun servicesInVisibleMonth(): List<PlannedService> = document.services.filter { service ->
        parseStoredDate(service.date)?.let { YearMonth.from(it) == visibleMonth } == true
    }

    /**
     * The most recent service planned before [selectedDate], which is what "copy last week's" means.
     *
     * Before rather than nearest: a planner is looking at a date that has not happened yet, and the
     * thing worth copying is the last one that did.
     */
    fun mostRecentServiceBefore(): PlannedService? = document.services
        .filter { (parseStoredDate(it.date) ?: LocalDate.MAX) < selectedDate }
        .maxByOrNull { it.date + it.startTime }

    /**
     * What a new service can start from: nothing, or a copy of the most recent service of each kind.
     *
     * Saved templates — the design's `Sunday Morning · Template` entries — need a template store,
     * which is a later phase. These are real services, so the list is never a promise the planner
     * cannot keep.
     */
    fun templateOptions(): List<ServiceTemplate> {
        val saved = document.templates.map { ServiceTemplate.Saved(it) }
        val recentByKind = ServiceKind.entries.mapNotNull { kind ->
            document.services
                .filter { it.kind == kind.id && (parseStoredDate(it.date) ?: LocalDate.MAX) < selectedDate }
                .maxByOrNull { it.date + it.startTime }
        }
        return listOf(ServiceTemplate.Blank) + saved + recentByKind.map { ServiceTemplate.CopyOf(it) }
    }

    /** Adds a service on [date] -- the selected day unless another was chosen -- and opens it. */
    fun addService(
        name: String,
        startTime: String,
        kind: ServiceKind,
        template: ServiceTemplate = ServiceTemplate.Blank,
        date: LocalDate = selectedDate,
    ): PlannedService {
        val added = document.addingService(name, startTime, kind, template, date)
        commit(added.document)
        select(date)
        selectedServiceId = added.service.id
        return added.service
    }

    /** Saves an edited service -- see [editingService] -- and follows it to a new date. */
    fun updateService(service: PlannedService, wholeSeries: Boolean = false) {
        val edited = document.editingService(service, wholeSeries)
        commit(edited.document)
        val target = edited.service
        if (target.date != storedDate(selectedDate)) {
            parseStoredDate(target.date)?.let(::select)
            selectedServiceId = target.id
        }
    }

    fun deleteService(id: String, wholeSeries: Boolean = false) {
        val ids = document.idsToDelete(id, wholeSeries)
        if (ids.isEmpty()) return
        commit(document.deletingService(id, wholeSeries))
        if (selectedServiceId in ids) {
            selectedServiceId = servicesOnDay.firstOrNull()?.id
        }
    }

    // ── Copy ──────────────────────────────────────────────────────────────────

    /** Plans a copy of [service] on each of [dates] -- see [copyingService]. One commit for the lot. */
    fun copyService(
        service: PlannedService,
        dates: List<LocalDate>,
        includeRunOfShow: Boolean,
        includeCues: Boolean,
        repeat: ServiceRepeat = ServiceRepeat.NONE,
    ) {
        if (dates.isEmpty()) return
        commit(document.copyingService(service, dates, includeRunOfShow, includeCues, repeat))
    }

    // ── Templates ─────────────────────────────────────────────────────────────

    /** Saves [service]'s run of show as a template called [name] -- see [savingTemplate]. */
    fun saveTemplate(
        service: PlannedService,
        name: String,
        includeSections: Boolean = true,
        includeItems: Boolean = true,
        includeCues: Boolean = true,
    ) {
        if (name.isBlank()) return
        commit(document.savingTemplate(service, name, TemplateParts(includeSections, includeItems, includeCues)))
    }

    fun deleteTemplate(id: String) {
        commit(document.withoutTemplate(id))
    }

    /** Times every row of the service from the first one -- see [layingOutTimes]. */
    fun layOutTimes(serviceId: String) = commitIfFound(serviceId) { layingOutTimes(serviceId) }

    // ── Cues ──────────────────────────────────────────────────────────────────

    /** Ticks or unticks one cue -- "skip this one" -- without touching the rest. */
    fun setCueEnabled(serviceId: String, cueId: String, enabled: Boolean) {
        val service = document.serviceById(serviceId) ?: return
        if (service.cueRows().none { it.id == cueId }) return
        commit(document.settingCueEnabled(serviceId, cueId, enabled))
    }

    /** Arms or disarms every cue on the service at once. */
    fun setArmed(serviceId: String, armed: Boolean) = commitIfFound(serviceId) { settingArmed(serviceId, armed) }

    // ── Run of show ───────────────────────────────────────────────────────────
    fun addItems(serviceId: String, items: List<ScheduleItem>, at: Int? = null) =
        commitIfFound(serviceId) { addingRows(serviceId, items, at) }

    /** Swaps the row [itemId] for [items], keeping its place -- see [replacingRow]. */
    fun replaceItem(serviceId: String, itemId: String, items: List<ScheduleItem>) =
        commitIfRow(serviceId, itemId) { replacingRow(serviceId, itemId, items) }

    /** Swaps one row for [item], which carries the same id -- see [correctingRow]. */
    fun updateItem(serviceId: String, item: ScheduleItem) =
        commitIfRow(serviceId, item.id) { correctingRow(serviceId, item) }

    fun removeItem(serviceId: String, itemId: String) = commitIfFound(serviceId) { removingRow(serviceId, itemId) }

    /** Moves the row at [from] to [to], both indices into the run of show. */
    fun moveItem(serviceId: String, from: Int, to: Int) {
        val service = document.serviceById(serviceId) ?: return
        if (from !in service.items.indices) return
        commit(document.movingRow(serviceId, from, to))
    }

    /** Sets a row's planned length, or clears it -- see [settingPlannedSeconds]. */
    fun setPlannedSeconds(serviceId: String, itemId: String, seconds: Int?) =
        commitIfFound(serviceId) { settingPlannedSeconds(serviceId, itemId, seconds) }

    /** Sets how a row runs -- its start, repeats and end. The default entry is dropped, not stored. */
    fun setTiming(serviceId: String, itemId: String, timing: RowTiming) =
        commitIfFound(serviceId) { settingRowTiming(serviceId, itemId, timing) }

    /** Commits [edit] when service [serviceId] exists; nothing is written when it does not. */
    private inline fun commitIfFound(serviceId: String, edit: CalendarDocument.() -> CalendarDocument) {
        if (document.serviceById(serviceId) == null) return
        commit(document.edit())
    }

    /** As [commitIfFound], when the service also holds row [itemId]. */
    private inline fun commitIfRow(serviceId: String, itemId: String, edit: CalendarDocument.() -> CalendarDocument) {
        val service = document.serviceById(serviceId) ?: return
        if (service.items.none { it.id == itemId }) return
        commit(document.edit())
    }
    // ── The song library ──────────────────────────────────────────────────────

    /** Every songbook the loaded library holds, for an editor that offers a list of them. */
    fun songbooks(): List<String> = songs.map { it.songbook }
        .filter { it.isNotBlank() }
        .distinct()
        .sortedBy { it.lowercase() }

    /**
     * Writes an edited song back to the library folder and refreshes the list behind the picker.
     *
     * The folder is the app's real song folder — what is written here is what the Songs tab reads
     * on its next scan, which is the same contract the Song Library Manager works under.
     */
    suspend fun saveSong(original: SongItem, edited: SongItem, io: CoroutineDispatcher = Dispatchers.IO) {
        val folder = songFolder ?: return
        withContext(io) {
            runCatching { SongLibrary(folder).save(mapOf(original.sourceFile to original), listOf(edited)) }
        }
        // Re-read rather than patching the in-memory list: saving can move the file (a renumber or
        // a songbook change is a move), so the row's identity may not be what it was.
        songs = withContext(io) { runCatching { SongLibrary(folder).load() }.getOrDefault(songs) }
    }

    // ── Preferences ───────────────────────────────────────────────────────────

    fun updatePreferences(preferences: CalendarPreferences) {
        commit(document.copy(preferences = preferences))
    }

    /** Adds a section, or does nothing if one by that name already exists -- see [addingSection]. */
    fun addSection(name: String, colorHex: String) = commitIfChanged(document.addingSection(name, colorHex))

    fun setSectionColor(name: String, colorHex: String) = commit(document.settingSectionColor(name, colorHex))

    /** Renames a section, leaving headings already placed in a run of show untouched. */
    fun renameSection(from: String, to: String) = commitIfChanged(document.renamingSection(from, to))

    fun removeSection(name: String) = commit(document.removingSection(name))

    private fun commitIfChanged(next: CalendarDocument) {
        if (next != document) commit(next)
    }

    // ── Persistence ───────────────────────────────────────────────────────────
    /**
     * The one place the document changes, and the one place it is written.
     *
     * Saving here rather than at each call site is what makes "every mutation is saved" true by
     * construction instead of by everyone remembering — and, since this is also the only place a
     * service can change, the one place each one's [PlannedService.updatedAt] is stamped. Two
     * machines sharing this file decide *per service* which copy is newer, so a stamp that was
     * only written sometimes would lose whichever edit forgot it.
     */
    private fun commit(next: CalendarDocument) {
        val stamped = next.stampingChanged(document, now())
        document = stamped
        // Written on the store's background writer: this runs on the event thread, on every edit.
        store.saveInBackground(stamped, onSaved)
    }

    /**
     * Takes what is on disk now and folds it into what is open here — see
     * [CalendarDocument.mergedWith].
     *
     * Called when the file changes underneath, which is what a shared folder does when the other
     * machine saves. The result is written back, so both copies end up holding the merge rather
     * than each holding half of it.
     */
    suspend fun reloadMerging(io: CoroutineDispatcher = Dispatchers.IO) {
        val onDisk = withContext(io) { store.load() }.document.withCuesAsRows().withUniqueRowIds()
        if (onDisk == document) return
        val merged = document.mergedWith(onDisk, now())
        document = merged
        // Only when the merge added something the file did not have: two machines writing the same
        // merge back at each other is a loop, and an identical document is not worth a write.
        if (merged != onDisk) store.saveInBackground(merged, onSaved)
        if (selectedServiceId != null && document.serviceById(selectedServiceId!!) == null) {
            selectedServiceId = servicesOnDay.firstOrNull()?.id
        }
    }
}
