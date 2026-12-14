package org.churchpresenter.schedule

import org.churchpresenter.calendar.model.clockText
import org.churchpresenter.calendar.model.localeUses24HourClock
import org.churchpresenter.calendar.model.scheduleClocks
import org.churchpresenter.calendar.model.storedTime
import org.churchpresenter.core.models.schedule.ScheduleItem

/** How far the service has got: the rows on screen now, and those that have been and gone. */
data class ScheduleProgress(
    val liveIds: Set<String> = emptySet(),
    val doneIds: Set<String> = emptySet(),
)

/** When a row is due, as its row shows it; [estimated] when reckoned rather than pinned. */
data class ScheduleRowTime(val text: String, val estimated: Boolean)

/** What [advanceProgress] asks about the outputs, and the two rows that break a tie. */
class ScheduleOnAir(
    val liveRowId: String?,
    val selectedId: String?,
    /** Whether what is up is enough to call a row live. */
    val isOnAir: (ScheduleItem) -> Boolean,
    /** Whether a row already live is still up. */
    val isStillOn: (ScheduleItem) -> Boolean,
)

/**
 * [previous] moved on to what the outputs show now.
 *
 * A live row stays live while it is still on, and is done once it does not. At most one row of
 * each kind is live: of those on air, the one the Schedule last put live, then one
 * already live, then the selected one, then the first not yet done. A row that comes back is no
 * longer done. Ids of removed rows are kept, so undoing a removal restores their state.
 */
fun advanceProgress(
    previous: ScheduleProgress,
    rows: List<ScheduleItem>,
    onAir: ScheduleOnAir,
): ScheduleProgress {
    val shown = rows.filter { it.canBeOnScreen() }
    val still = shown.filter { it.id in previous.liveIds && onAir.isStillOn(it) }
    val matches = shown.filter(onAir.isOnAir)
    val live = (matches + still).groupBy { it::class }.values.map { sameKind ->
        val matching = sameKind.filter { it in matches }
        val staying = sameKind.filter { it in still }
        val chosen = sameKind.firstOrNull { it.id == onAir.liveRowId }
            ?: staying.firstOrNull { it in matching }
            ?: staying.firstOrNull()
            ?: matching.firstOrNull { it.id == onAir.selectedId }
            ?: matching.firstOrNull { it.id !in previous.doneIds }
            ?: matching.first()
        chosen.id
    }.toSet()
    return ScheduleProgress(liveIds = live, doneIds = previous.doneIds + previous.liveIds - live)
}

/** Moves [ScheduleViewModel.progress] on -- see [advanceProgress]. */
fun ScheduleViewModel.trackProgress(isOnAir: (ScheduleItem) -> Boolean, isStillOn: (ScheduleItem) -> Boolean) {
    val onAir = ScheduleOnAir(liveRowId, selectedItemId, isOnAir, isStillOn)
    progress = advanceProgress(progress, scheduleItems, onAir)
}

/** Forgets that the row [id] is done, as if it had not run yet; the other rows keep theirs. */
fun ScheduleViewModel.markNotDone(id: String) {
    progress = progress.copy(doneIds = progress.doneIds - id)
}

/** Forgets which rows are done; what is on screen stays live. */
fun ScheduleViewModel.resetProgress() {
    progress = progress.copy(doneIds = emptySet())
}

/** When each row is due, by row id, for the rows that have a time. */
fun ScheduleViewModel.rowTimes(): Map<String, ScheduleRowTime> {
    val rows = scheduleItems.toList()
    val clocks = scheduleClocks(rows, timing, serviceStartTime)
    val use24Hour = localeUses24HourClock()
    return rows.mapNotNull { row ->
        val pinned = timingFor(row.id).startAt
        val clock = clocks[row.id]
        val stored = pinned.ifEmpty { clock?.let { storedTime(it.time) } ?: return@mapNotNull null }
        val estimated = pinned.isEmpty() && clock?.exact != true
        row.id to ScheduleRowTime(clockText(stored, use24Hour), estimated)
    }.toMap()
}
