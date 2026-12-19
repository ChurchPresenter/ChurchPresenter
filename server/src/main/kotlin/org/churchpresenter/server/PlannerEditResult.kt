package org.churchpresenter.server

import org.churchpresenter.calendar.model.CalendarDocument
import org.churchpresenter.calendar.model.PlannedService
import org.churchpresenter.calendar.model.ServiceKind
import org.churchpresenter.calendar.model.ServiceRepeat
import org.churchpresenter.calendar.model.ServiceTemplate
import org.churchpresenter.calendar.model.TemplateParts
import org.churchpresenter.calendar.model.addingRows
import org.churchpresenter.calendar.model.addingSection
import org.churchpresenter.calendar.model.addingService
import org.churchpresenter.calendar.model.copyingService
import org.churchpresenter.calendar.model.deletingService
import org.churchpresenter.calendar.model.editingService
import org.churchpresenter.calendar.model.layingOutTimes
import org.churchpresenter.calendar.model.movingRow
import org.churchpresenter.calendar.model.removingRow
import org.churchpresenter.calendar.model.removingSection
import org.churchpresenter.calendar.model.renamingSection
import org.churchpresenter.calendar.model.replacingRow
import org.churchpresenter.calendar.model.savingTemplate
import org.churchpresenter.calendar.model.settingArmed
import org.churchpresenter.calendar.model.settingCueEnabled
import org.churchpresenter.calendar.model.settingPlannedSeconds
import org.churchpresenter.calendar.model.settingRowTiming
import org.churchpresenter.calendar.model.settingSectionColor
import org.churchpresenter.calendar.sync.RemoteRow
import org.churchpresenter.calendar.sync.Resolver
import org.churchpresenter.calendar.sync.WireLimits

private const val MAX_COPY_DATES = 104

/** A document after a planner's edit, and the id of a service the edit made, or empty. */
internal data class PlannerEditResult(val document: CalendarDocument, val serviceId: String = "")

/**
 * What [edit] does to [document]. Rows the planner sent are rebuilt by [resolve]; text is cleaned
 * and capped, as a phone's is. Pure, so the rules are tested without a server.
 *
 * @throws PlannerEditFailure.Missing when the service, row or template it names is not there.
 * @throws PlannerEditFailure.Invalid when a date, a time or the rows cannot be used.
 */
internal fun plannerEditResult(document: CalendarDocument, edit: PlannerEdit, resolve: RowResolver): PlannerEditResult =
    when (edit) {
        is PlannerEdit.AddService -> document.addServiceFrom(edit)
        is PlannerEdit.UpdateService -> PlannerEditResult(document.updateServiceFrom(edit))
        is PlannerEdit.DeleteService -> {
            val service = document.requireService(edit.serviceId)
            PlannerEditResult(document.deletingService(service.id, edit.wholeSeries))
        }
        is PlannerEdit.CopyService -> PlannerEditResult(document.copyServiceFrom(edit))
        is PlannerEdit.SaveTemplate -> PlannerEditResult(
            document.savingTemplate(
                document.requireService(edit.serviceId),
                cleanName(edit.name).ifEmpty { throw PlannerEditFailure.Invalid() },
                TemplateParts(edit.includeSections, edit.includeItems, edit.includeCues),
            ),
        )
        is PlannerEdit.DeleteTemplate -> {
            if (document.templates.none { it.id == edit.templateId }) throw PlannerEditFailure.Missing()
            PlannerEditResult(document.withoutTemplate(edit.templateId))
        }
        is PlannerEdit.SectionEdit -> PlannerEditResult(document.sectionEdit(edit))
        is PlannerEdit.RowEdit -> PlannerEditResult(document.rowEdit(edit, resolve))
    }

/** An edit to one service's run of show or its cues. */
private fun CalendarDocument.rowEdit(edit: PlannerEdit.RowEdit, resolve: RowResolver): CalendarDocument {
    val service = requireService(edit.serviceId)
    return when (edit) {
        is PlannerEdit.LayOutTimes -> layingOutTimes(service.id)
        is PlannerEdit.SetArmed -> settingArmed(service.id, edit.armed)
        is PlannerEdit.SetCueEnabled -> settingCueEnabled(service.requireRow(edit.rowId), edit.rowId, edit.enabled)
        is PlannerEdit.AddRows -> addingRows(service.id, resolvedRows(edit.rows, resolve), edit.at)
        is PlannerEdit.ReplaceRow ->
            replacingRow(service.requireRow(edit.rowId), edit.rowId, resolvedRows(edit.rows, resolve))
        is PlannerEdit.RemoveRow -> removingRow(service.requireRow(edit.rowId), edit.rowId)
        is PlannerEdit.MoveRow -> {
            if (edit.from !in service.items.indices) throw PlannerEditFailure.Missing()
            movingRow(service.id, edit.from, edit.to)
        }
        is PlannerEdit.SetPlannedSeconds -> settingPlannedSeconds(
            service.requireRow(edit.rowId),
            edit.rowId,
            edit.seconds?.coerceIn(0, WireLimits.MAX_PLANNED_SECONDS),
        )
        is PlannerEdit.SetTiming ->
            settingRowTiming(service.requireRow(edit.rowId), edit.rowId, Resolver.cleanTiming(edit.timing))
    }
}

private fun CalendarDocument.sectionEdit(edit: PlannerEdit.SectionEdit): CalendarDocument = when (edit) {
    is PlannerEdit.AddSection -> addingSection(cleanName(edit.name), sectionColor(edit.color))
    is PlannerEdit.SetSectionColor -> settingSectionColor(edit.name, sectionColor(edit.color))
    is PlannerEdit.RenameSection -> renamingSection(edit.from, cleanName(edit.to))
    is PlannerEdit.RemoveSection -> removingSection(edit.name)
}

private fun CalendarDocument.addServiceFrom(edit: PlannerEdit.AddService): PlannerEditResult {
    val template = when {
        edit.from.isEmpty() -> ServiceTemplate.Blank
        else -> templates.firstOrNull { it.id == edit.from }?.let { ServiceTemplate.Saved(it) }
            ?: serviceById(edit.from)?.let { ServiceTemplate.CopyOf(it) }
            ?: throw PlannerEditFailure.Missing()
    }
    val added = addingService(
        name = cleanName(edit.name).ifEmpty { throw PlannerEditFailure.Invalid() },
        startTime = requireTime(edit.startTime),
        kind = ServiceKind.from(edit.kind),
        template = template,
        date = requireDate(edit.date),
    )
    return PlannerEditResult(added.document, added.service.id)
}

private fun CalendarDocument.updateServiceFrom(edit: PlannerEdit.UpdateService): CalendarDocument {
    val service = requireService(edit.serviceId)
    val edited = service.copy(
        date = requireDate(edit.date).toString(),
        name = cleanName(edit.name).ifEmpty { service.name },
        startTime = requireTime(edit.startTime),
        kind = ServiceKind.from(edit.kind).id,
    )
    return editingService(edited, edit.wholeSeries).document
}

private fun CalendarDocument.copyServiceFrom(edit: PlannerEdit.CopyService): CalendarDocument {
    val service = requireService(edit.serviceId)
    val dates = edit.dates.take(MAX_COPY_DATES).map(::requireDate).distinct()
    if (dates.isEmpty()) throw PlannerEditFailure.Invalid()
    return copyingService(service, dates, edit.includeRunOfShow, edit.includeCues, ServiceRepeat.from(edit.repeat))
}

private fun resolvedRows(rows: List<RemoteRow>, resolve: RowResolver) =
    resolve(rows.take(WireLimits.ROWS_PER_SERVICE)).ifEmpty { throw PlannerEditFailure.Invalid() }

private fun CalendarDocument.requireService(id: String): PlannedService =
    serviceById(id) ?: throw PlannerEditFailure.Missing()

/** This service's id, once [rowId] is known to be one of its rows. */
private fun PlannedService.requireRow(rowId: String): String {
    if (items.none { it.id == rowId }) throw PlannerEditFailure.Missing()
    return id
}
