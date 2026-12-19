package org.churchpresenter.server

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.churchpresenter.calendar.CalendarStore
import org.churchpresenter.calendar.PresetStore
import org.churchpresenter.calendar.model.CalendarDocument
import org.churchpresenter.calendar.model.ItemPreset
import org.churchpresenter.calendar.model.PlannedService
import org.churchpresenter.calendar.model.runClocks
import org.churchpresenter.calendar.model.stampingChanged
import org.churchpresenter.calendar.model.withCuesAsRows
import org.churchpresenter.calendar.model.withUniqueRowIds
import org.churchpresenter.calendar.sync.Projection
import org.churchpresenter.calendar.sync.RemoteRow
import org.churchpresenter.calendar.sync.Resolver
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.core.models.songs.SongItem
import java.io.File
import java.time.Instant
import java.time.LocalDate

/** Why an edit was not applied; each is answered with its own status. */
internal sealed class PlannerEditFailure : Exception() {
    /** The service changed since the page read it. */
    class Stale : PlannerEditFailure()

    /** The service, template or row the edit names is not there. */
    class Missing : PlannerEditFailure()

    /** The edit itself makes no sense: a bad date, no rows that could be rebuilt. */
    class Invalid : PlannerEditFailure()
}

/**
 * The web planner's side of `calendar.json`: reads it, and writes an edit into it.
 *
 * Every write is read, edit, stamp, save under one lock, so two browsers editing at once cannot
 * interleave. The Calendar Manager window and the relay sync watch the file and fold a change in
 * by service (`CalendarFileWatcher`, `CalendarDocument.mergedWith`), so a web edit shows in an open
 * window and goes to the phones without either of them being told. The edits themselves are the
 * window's own, in `:calendar-core` (`ServiceEdits.kt`, `RowEdits.kt`, `SectionEdits.kt`).
 */
internal class PlannerCalendar(
    folder: File,
    private val now: () -> Instant = { Instant.now() },
) {
    private val store = CalendarStore(folder)
    private val presetStore = PresetStore(folder)
    private val lock = Mutex()

    /** The calendar as stored, in the shape the window opens it in. */
    fun document(): CalendarDocument = store.load().document.withCuesAsRows().withUniqueRowIds()

    /** Every preset saved from the app's tabs, newest first. */
    fun presets(): List<ItemPreset> = presetStore.load().presets.sortedByDescending { it.savedAt }

    /**
     * Applies [edit] and saves the result; the id of a service it made, or empty.
     *
     * @throws PlannerEditFailure when the edit is stale, names something gone, or is malformed.
     */
    suspend fun apply(edit: PlannerEdit, songs: List<SongItem>): String = lock.withLock {
        val before = document()
        edit.expect?.let { expected -> checkFresh(before, edit, expected) }
        val resolver = Resolver(songs, presets(), LocalDate.now(), now())
        val result = plannerEditResult(before, edit) { rows -> rows.mapNotNull(resolver::resolveNewRow) }
        if (result.document != before) store.save(result.document.stampingChanged(before, now()))
        result.serviceId
    }

    private fun checkFresh(document: CalendarDocument, edit: PlannerEdit, expected: String) {
        val service = document.serviceById(edit.serviceIdOrEmpty()) ?: throw PlannerEditFailure.Missing()
        if (service.updatedAt != expected) throw PlannerEditFailure.Stale()
    }
}

/** The service an edit is about, or empty for one that is about the whole calendar. */
internal fun PlannerEdit.serviceIdOrEmpty(): String = when (this) {
    is PlannerEdit.RowEdit -> serviceId
    is PlannerEdit.UpdateService -> serviceId
    is PlannerEdit.DeleteService -> serviceId
    else -> ""
}

/** The services from [from] to [to], both `YYYY-MM-DD` and inclusive, as the page draws them. */
internal fun CalendarDocument.plannerServices(from: String, to: String): List<PlannerService> = services
    .filter { it.date in from..to }
    .sortedWith(compareBy({ it.date }, { it.startTime }))
    .map { it.asPlannerService() }

internal fun PlannedService.asPlannerService(): PlannerService {
    val clocks = runClocks(this)
    return PlannerService(
        id = id,
        date = date,
        name = name,
        startTime = startTime,
        kind = kind,
        armed = armed,
        seriesId = seriesId,
        repeat = repeat,
        updatedAt = updatedAt,
        rows = items.map { item ->
            val clock = clocks[item.id]
            item.asPlannerRow().copy(
                plannedSeconds = plannedSeconds[item.id],
                timing = timing[item.id],
                clock = clock?.time?.let { "%02d:%02d".format(it.hour, it.minute) }.orEmpty(),
                clockExact = clock?.exact ?: true,
                unresolved = unresolvedRows[item.id].orEmpty(),
            )
        },
        plannedTotalSeconds = plannedTotalSeconds(),
    )
}

/** A row as the page draws it: the wire's kind and title, and what lets the picker open it again. */
internal fun ScheduleItem.asPlannerRow(): PlannerRow {
    val kind = Projection.kindOf(this)
    return when (this) {
        is ScheduleItem.LabelItem -> PlannerRow(id, kind, text, color = backgroundColor)
        is ScheduleItem.SongItem -> PlannerRow(id, kind, title, subtitle = songbookLine(), songId = songId)
        is ScheduleItem.BibleVerseItem -> PlannerRow(id, kind, displayText, bookId = bookId)
        is ScheduleItem.MinistryItem -> PlannerRow(id, kind, title, subtitle = detail)
        is ScheduleItem.CueItem -> PlannerRow(
            id,
            kind,
            displayText,
            cueAt = absoluteTime,
            cueOffsetMinutes = offsetMinutes,
            enabled = enabled,
        )
        else -> PlannerRow(id, kind, displayText)
    }
}

private fun ScheduleItem.SongItem.songbookLine(): String =
    if (songNumber > 0) "$songbook · $songNumber" else songbook

/** The rows a planner sent, rebuilt here; [RemoteRow.Ref] and bad ids drop out. */
internal typealias RowResolver = (List<RemoteRow>) -> List<ScheduleItem>
