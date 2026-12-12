package org.churchpresenter.calendar.model

import org.churchpresenter.core.models.schedule.RowTiming
import org.churchpresenter.core.models.schedule.ScheduleItem

/*
 * What the planner can do to a service's run of show, as plain functions of the document: rows
 * added, replaced, corrected, removed and moved, a row's planned length and timing, and the cues.
 *
 * Shared by the Calendar Manager window and the web planner. Each returns the document unchanged
 * when the service or row it names is not there, which is what a stale request from another
 * screen comes to.
 */

/** Applies [edit] to service [serviceId], or returns the document unchanged when it is gone. */
private inline fun CalendarDocument.editing(serviceId: String, edit: (PlannedService) -> PlannedService?) =
    serviceById(serviceId)?.let(edit)?.let(::withService) ?: this

/** Adds [items] to service [serviceId] at [at], or at the end. */
fun CalendarDocument.addingRows(serviceId: String, items: List<ScheduleItem>, at: Int? = null) =
    editing(serviceId) { service ->
        val next = service.items.toMutableList()
        next.addAll(at?.coerceIn(0, next.size) ?: next.size, items)
        service.copy(items = next)
    }

/**
 * Swaps row [itemId] for [items], keeping its place in the order.
 *
 * The planned length is deliberately **not** carried over: the replacement is a different thing, and
 * an estimate measured for the song that was there says nothing about the one that now is.
 */
fun CalendarDocument.replacingRow(serviceId: String, itemId: String, items: List<ScheduleItem>) =
    editing(serviceId) { service ->
        val index = service.items.indexOfFirst { it.id == itemId }
        if (index < 0) return@editing null
        val next = service.items.toMutableList()
        next.removeAt(index)
        next.addAll(index, items)
        service.copy(items = next, plannedSeconds = service.plannedSeconds - itemId)
    }

/**
 * Swaps one row for [item], which carries the same id -- a row pointed at a file that moved. Unlike
 * [replacingRow], the planned length and timing stay: it is the same row, corrected.
 */
fun CalendarDocument.correctingRow(serviceId: String, item: ScheduleItem) =
    editing(serviceId) { service ->
        val index = service.items.indexOfFirst { it.id == item.id }
        if (index < 0) return@editing null
        service.copy(items = service.items.toMutableList().also { it[index] = item })
    }

/** Removes row [itemId], and its estimate with it, or the totals keep counting a row nobody sees. */
fun CalendarDocument.removingRow(serviceId: String, itemId: String) =
    editing(serviceId) { service ->
        service.copy(
            items = service.items.filterNot { it.id == itemId },
            plannedSeconds = service.plannedSeconds - itemId,
        )
    }

/** Moves the row at [from] to [to], both indices into the run of show. */
fun CalendarDocument.movingRow(serviceId: String, from: Int, to: Int) =
    editing(serviceId) { service ->
        if (from !in service.items.indices) return@editing null
        val next = service.items.toMutableList()
        val item = next.removeAt(from)
        next.add(to.coerceIn(0, next.size), item)
        service.copy(items = next)
    }

/**
 * Sets a row's planned length, or clears it when [seconds] is null. On a duration timer the length
 * *is* the timer, so typing `10:00` on one makes it a ten-minute countdown rather than an estimate
 * beside a fifteen-minute one.
 */
fun CalendarDocument.settingPlannedSeconds(serviceId: String, itemId: String, seconds: Int?) =
    editing(serviceId) { service ->
        val next = if (seconds == null) {
            service.plannedSeconds - itemId
        } else {
            service.plannedSeconds + (itemId to seconds)
        }
        val rows = service.items.map { row ->
            val timer = (row as? ScheduleItem.AnnouncementItem)?.takeIf { it.id == itemId && it.isDurationTimer() }
            if (seconds != null && timer != null) timer.withTimerSeconds(seconds) else row
        }
        service.copy(items = rows, plannedSeconds = next)
    }

/** Sets how a row runs -- its start, repeats and end. The default entry is dropped, not stored. */
fun CalendarDocument.settingRowTiming(serviceId: String, itemId: String, timing: RowTiming) =
    editing(serviceId) { service ->
        service.copy(timing = if (timing.isDefault()) service.timing - itemId else service.timing + (itemId to timing))
    }

/** Ticks or unticks one cue -- "skip this one" -- in place, without touching the rest. */
fun CalendarDocument.settingCueEnabled(serviceId: String, cueId: String, enabled: Boolean) =
    editing(serviceId) { service ->
        val cue = service.cueRows().firstOrNull { it.id == cueId } ?: return@editing null
        service.copy(items = service.items.map { if (it.id == cueId) cue.copy(enabled = enabled) else it })
    }

/** Arms or disarms every cue on the service at once. */
fun CalendarDocument.settingArmed(serviceId: String, armed: Boolean) =
    editing(serviceId) { it.copy(armed = armed) }
