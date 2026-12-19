package org.churchpresenter.calendar.model

import org.churchpresenter.core.models.schedule.ScheduleItem
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/*
 * What the planner can do to a service, as plain functions of the document: adding, editing,
 * deleting and copying a service, saving it as a template, and laying out its times.
 *
 * The Calendar Manager window and the web planner both call these, so the two cannot come to
 * disagree about what an edit means. None of them saves or stamps `updatedAt`: the caller commits
 * the result, which is where both happen.
 */

/** A new id; a parameter on each edit so a test can pin it. */
private fun randomId(): String = UUID.randomUUID().toString()

/** A document after an edit, and the service the edit made. */
data class AddedService(val document: CalendarDocument, val service: PlannedService)

/**
 * Adds a service on [date] named [name] at [startTime], its rows taken from [template].
 *
 * Copied rows are re-keyed, or the new service and the one it came from share row ids, and
 * `plannedSeconds` is keyed by them: editing one estimate would move the other's too.
 */
fun CalendarDocument.addingService(
    name: String,
    startTime: String,
    kind: ServiceKind,
    template: ServiceTemplate,
    date: LocalDate,
    newId: () -> String = ::randomId,
): AddedService {
    val rows = when (template) {
        ServiceTemplate.Blank -> CopiedRows(emptyList(), emptyMap())
        is ServiceTemplate.CopyOf ->
            copiedRows(template.service.items, template.service.plannedSeconds, template.service.timing)
        is ServiceTemplate.Saved ->
            copiedRows(template.template.items, template.template.plannedSeconds, template.template.timing)
        is ServiceTemplate.FromSchedule -> scheduleRows(template.items)
    }
    val service = PlannedService(
        id = newId(),
        date = storedDate(date),
        name = name,
        startTime = startTime,
        kind = kind.id,
        items = rows.items,
        plannedSeconds = rows.plannedSeconds,
        timing = rows.timing,
        armed = preferences.armByDefault,
    )
    return AddedService(withService(service), service)
}

/**
 * The Schedule tab's rows as a new service's, **ids kept** so the Schedule is recognised as
 * this service afterwards. A row whose id another service already holds -- one loaded from the
 * calendar and kept -- is the one exception: sharing it would tie the two services together.
 */
private fun CalendarDocument.scheduleRows(items: List<ScheduleItem>): CopiedRows {
    val taken = services.flatMapTo(HashSet()) { service -> service.items.map { it.id } }
    return CopiedRows(items.map { if (it.id in taken) it.withNewId() else it }, emptyMap())
}

/**
 * Saves an edited service, and moves its plan with it; the result and the edited service as stored.
 *
 * A start time that changed carries every pinned row and cue by the same amount, so a pre-service
 * sequence built as `−20 / −15 / −5` still reads that way after the service moves. See
 * [withStartMovedFrom]. With [wholeSeries], the name, time and kind go to every other occurrence of
 * its series too, each shifted by its *own* difference; never the run of show, as each week's is its
 * own. A new date moves this service alone.
 */
fun CalendarDocument.editingService(service: PlannedService, wholeSeries: Boolean = false): AddedService {
    val target = serviceById(service.id)
        ?.let { service.withStartMovedFrom(it.startTime) }
        ?: service
    val siblings = if (wholeSeries) servicesInSeries(service.seriesId) else emptyList()
    val updated = siblings
        .filterNot { it.id == service.id }
        .map {
            it.copy(name = service.name, startTime = service.startTime, kind = service.kind)
                .withStartMovedFrom(it.startTime)
        }
    return AddedService(withServices(listOf(target) + updated), target)
}

/** The ids [deletingService] removes: [id], or with [wholeSeries] every service of its series. */
fun CalendarDocument.idsToDelete(id: String, wholeSeries: Boolean = false): List<String> {
    val target = serviceById(id) ?: return emptyList()
    return if (wholeSeries && target.isInSeries()) servicesInSeries(target.seriesId).map { it.id } else listOf(id)
}

/** Deletes service [id], or with [wholeSeries] its whole series, leaving a tombstone stamped [at]. */
fun CalendarDocument.deletingService(id: String, wholeSeries: Boolean = false, at: Instant = Instant.now()) =
    idsToDelete(id, wholeSeries).fold(this) { current, each -> current.withoutService(each, at) }

/**
 * Plans a copy of [service] on each of [dates] -- the Copy sheet's **Paste** and **Create N**.
 *
 * With [includeRunOfShow] each copy gets its own re-keyed run of show, and with [includeCues] the
 * cue rows in it; without either, an empty service with the same name, time and kind. A [repeat]
 * other than NONE makes the copies, and [service] itself unless it already belongs to one, a series,
 * which is what lets a later edit or delete reach all of them.
 */
fun CalendarDocument.copyingService(
    service: PlannedService,
    dates: List<LocalDate>,
    includeRunOfShow: Boolean,
    includeCues: Boolean,
    repeat: ServiceRepeat = ServiceRepeat.NONE,
    newId: () -> String = ::randomId,
): CalendarDocument {
    if (dates.isEmpty()) return this
    val seriesId = when {
        repeat == ServiceRepeat.NONE -> ""
        service.isInSeries() -> service.seriesId
        else -> newId()
    }
    val kept = service.items.filter { item ->
        if (item is ScheduleItem.CueItem) includeCues else includeRunOfShow
    }
    val copies = dates.map { date ->
        val rows = copiedRows(kept, service.plannedSeconds, service.timing)
        PlannedService(
            id = newId(),
            date = storedDate(date),
            name = service.name,
            startTime = service.startTime,
            kind = service.kind,
            items = rows.items,
            plannedSeconds = rows.plannedSeconds,
            timing = rows.timing,
            armed = service.armed,
            seriesId = seriesId,
            repeat = if (seriesId.isEmpty()) "" else repeat.id,
        )
    }
    val source = if (seriesId.isNotEmpty() && !service.isInSeries()) {
        listOf(service.copy(seriesId = seriesId, repeat = repeat.id))
    } else {
        emptyList()
    }
    return withServices(source + copies)
}

/** Which rows of a service [savingTemplate] keeps: the sheet's three Include boxes. */
data class TemplateParts(
    val sections: Boolean = true,
    val items: Boolean = true,
    val cues: Boolean = true,
)

/**
 * Saves [service]'s run of show as a template called [name], replacing one of the same name; the
 * document unchanged when [name] is blank.
 *
 * Replacing rather than duplicating: saving "Sunday Morning" again after improving it is the common
 * case, and two templates by one name are indistinguishable in the `Start from` list. [parts] are the
 * sheet's Include boxes: the headings alone make a skeleton to fill each week, the items alone a set
 * list without its structure, the cues the same automation every week without redoing it.
 */
fun CalendarDocument.savingTemplate(
    service: PlannedService,
    name: String,
    parts: TemplateParts = TemplateParts(),
    newId: () -> String = ::randomId,
): CalendarDocument {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return this
    val kept = service.items.filter { item ->
        when (item) {
            is ScheduleItem.LabelItem -> parts.sections
            is ScheduleItem.CueItem -> parts.cues
            else -> parts.items
        }
    }
    val rows = copiedRows(kept, service.plannedSeconds, service.timing)
    val existing = templates.firstOrNull { it.name.equals(trimmed, ignoreCase = true) }
    return withTemplate(
        SavedTemplate(
            id = existing?.id ?: newId(),
            name = trimmed,
            startTime = service.startTime,
            kind = service.kind,
            items = rows.items,
            plannedSeconds = rows.plannedSeconds,
            timing = rows.timing,
        ),
    )
}

/** Times every row of service [serviceId] from the first one -- see [withTimesLaidOut]. */
fun CalendarDocument.layingOutTimes(serviceId: String): CalendarDocument =
    serviceById(serviceId)?.let { withService(it.withTimesLaidOut()) } ?: this
