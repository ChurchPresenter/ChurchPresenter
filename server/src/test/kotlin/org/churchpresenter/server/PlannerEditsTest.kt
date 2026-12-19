package org.churchpresenter.server

import org.churchpresenter.calendar.model.CalendarDocument
import org.churchpresenter.calendar.model.CalendarPreferences
import org.churchpresenter.calendar.model.PlannedService
import org.churchpresenter.calendar.model.SavedTemplate
import org.churchpresenter.calendar.model.SectionStyle
import org.churchpresenter.calendar.sync.RemoteRow
import org.churchpresenter.core.models.schedule.CueAction
import org.churchpresenter.core.models.schedule.RowTiming
import org.churchpresenter.core.models.schedule.ScheduleItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** What each web planner edit does to the calendar, and what it refuses. */
class PlannerEditsTest {

    private fun song(id: String) =
        ScheduleItem.SongItem(id = id, songNumber = 5, title = "Song $id", songbook = "Hymns")
    private val cue = ScheduleItem.CueItem(id = "c", action = CueAction.BLANK)
    private val service = PlannedService(
        id = "svc",
        date = "2026-09-20",
        name = "Sunday",
        startTime = "10:00",
        items = listOf(song("a"), song("b"), cue),
        seriesId = "s",
    )
    private val doc = CalendarDocument(
        services = listOf(service, service.copy(id = "next", date = "2026-09-27")),
        templates = listOf(SavedTemplate("t", "Morning", "09:30", "special", listOf(song("x")))),
        preferences = CalendarPreferences(sections = listOf(SectionStyle("Worship", "#111111"))),
    )

    /** Rebuilds each row as a song with its own id, as the desktop's resolver would. */
    private val resolve: RowResolver = { rows -> rows.map { song(it.id) } }

    private fun apply(edit: PlannerEdit) = plannerEditResult(doc, edit, resolve)
    private fun rows(result: PlannerEditResult, id: String = "svc") =
        result.document.serviceById(id)?.items?.map { it.id }

    @Test
    fun `a service is added blank, from a template or as a copy, and its id comes back`() {
        val blank = apply(PlannerEdit.AddService("2026-10-04", "  Evening ", "18:00", "midweek"))
        val fromTemplate = apply(PlannerEdit.AddService("2026-10-04", "Morning", "09:30", "", from = "t"))
        val copy = apply(PlannerEdit.AddService("2026-10-04", "Again", "10:00", "", from = "svc"))

        assertEquals("Evening", blank.document.serviceById(blank.serviceId)?.name)
        assertEquals("midweek", blank.document.serviceById(blank.serviceId)?.kind)
        assertEquals(1, fromTemplate.document.serviceById(fromTemplate.serviceId)?.items?.size)
        assertEquals(3, copy.document.serviceById(copy.serviceId)?.items?.size)
    }

    @Test
    fun `a new service needs a name, a date, a time and a source that is there`() {
        assertFailsWith<PlannerEditFailure.Invalid> { apply(PlannerEdit.AddService("2026-10-04", " ", "10:00")) }
        assertFailsWith<PlannerEditFailure.Invalid> { apply(PlannerEdit.AddService("next week", "A", "10:00")) }
        assertFailsWith<PlannerEditFailure.Invalid> { apply(PlannerEdit.AddService("2026-10-04", "A", "25:99")) }
        assertFailsWith<PlannerEditFailure.Missing> {
            apply(PlannerEdit.AddService("2026-10-04", "A", "10:00", from = "gone"))
        }
    }

    @Test
    fun `an edit to a service saves its fields, and the series with it`() {
        val edited = apply(PlannerEdit.UpdateService("svc", "2026-09-21", "", "09:15", "special", wholeSeries = true))

        val moved = edited.document.serviceById("svc")!!
        assertEquals("2026-09-21", moved.date)
        assertEquals("Sunday", moved.name)
        assertEquals("09:15", moved.startTime)
        assertEquals("09:15", edited.document.serviceById("next")?.startTime)
    }

    @Test
    fun `a delete, a copy and a template reach the services they name`() {
        assertEquals(listOf("next"), apply(PlannerEdit.DeleteService("svc")).document.services.map { it.id })
        assertTrue(apply(PlannerEdit.DeleteService("svc", wholeSeries = true)).document.services.isEmpty())

        val copied = apply(PlannerEdit.CopyService("svc", listOf("2026-10-04", "2026-10-04"), repeat = "weekly"))
        assertEquals(3, copied.document.services.size)
        assertFailsWith<PlannerEditFailure.Invalid> { apply(PlannerEdit.CopyService("svc", emptyList())) }

        val saved = apply(PlannerEdit.SaveTemplate("svc", "Evening", includeCues = false))
        assertEquals(2, saved.document.templates.last().items.size)
        assertFailsWith<PlannerEditFailure.Invalid> { apply(PlannerEdit.SaveTemplate("svc", " ")) }

        assertTrue(apply(PlannerEdit.DeleteTemplate("t")).document.templates.isEmpty())
        assertFailsWith<PlannerEditFailure.Missing> { apply(PlannerEdit.DeleteTemplate("gone")) }
        assertFailsWith<PlannerEditFailure.Missing> { apply(PlannerEdit.DeleteService("gone")) }
    }

    @Test
    fun `rows are added rebuilt, replaced, moved and removed`() {
        val sent = listOf(RemoteRow.Ministry("n", "Prayer"))

        assertEquals(listOf("a", "n", "b", "c"), rows(apply(PlannerEdit.AddRows("svc", sent, at = 1))))
        assertEquals(listOf("n", "b", "c"), rows(apply(PlannerEdit.ReplaceRow("svc", "a", sent))))
        assertEquals(listOf("b", "a", "c"), rows(apply(PlannerEdit.MoveRow("svc", 0, 1))))
        assertEquals(listOf("b", "c"), rows(apply(PlannerEdit.RemoveRow("svc", "a"))))
    }

    @Test
    fun `rows that cannot be rebuilt, and rows or services that are gone, are refused`() {
        val nothing: RowResolver = { emptyList() }

        assertFailsWith<PlannerEditFailure.Invalid> {
            plannerEditResult(doc, PlannerEdit.AddRows("svc", listOf(RemoteRow.Ministry("n", "x"))), nothing)
        }
        assertFailsWith<PlannerEditFailure.Missing> { apply(PlannerEdit.RemoveRow("svc", "gone")) }
        assertFailsWith<PlannerEditFailure.Missing> { apply(PlannerEdit.MoveRow("svc", 7, 0)) }
        assertFailsWith<PlannerEditFailure.Missing> { apply(PlannerEdit.LayOutTimes("gone")) }
    }

    @Test
    fun `a row's length is capped, and its timing, cue and the service's arming are set`() {
        val long = apply(PlannerEdit.SetPlannedSeconds("svc", "a", Int.MAX_VALUE))
        val timed = apply(PlannerEdit.SetTiming("svc", "a", RowTiming(startAt = "10:05")))
        val skipped = apply(PlannerEdit.SetCueEnabled("svc", "c", enabled = false))
        val disarmed = apply(PlannerEdit.SetArmed("svc", armed = false))

        assertTrue((long.document.serviceById("svc")?.plannedSeconds?.get("a") ?: 0) < Int.MAX_VALUE)
        assertEquals("10:05", timed.document.serviceById("svc")?.timing?.get("a")?.startAt)
        assertEquals(false, (skipped.document.serviceById("svc")?.items?.last() as ScheduleItem.CueItem).enabled)
        assertEquals(false, disarmed.document.serviceById("svc")?.armed)
        assertEquals(doc.serviceById("svc")?.items?.size, rows(apply(PlannerEdit.LayOutTimes("svc")))?.size)
    }

    @Test
    fun `a timing from a browser is cleaned as a phone's is`() {
        val sent = RowTiming(startAt = "later", repeats = 1_000_000, atEnd = "explode")

        val stored = apply(PlannerEdit.SetTiming("svc", "a", sent)).document.serviceById("svc")?.timing?.get("a")

        assertEquals("", stored?.startAt)
        assertTrue((stored?.repeats ?: 0) < 1_000_000)
        assertEquals("hold", stored?.atEnd)
    }

    @Test
    fun `sections are added with a clean colour, recoloured, renamed and removed`() {
        val added = apply(PlannerEdit.AddSection("Prayer", "not a colour")).document.preferences.sections
        val recoloured = apply(PlannerEdit.SetSectionColor("Worship", "#ABCDEF")).document.preferences.sections

        assertEquals("#5B9DF5", added.last().colorHex)
        assertEquals("#ABCDEF", recoloured.single().colorHex)
        val renamed = apply(PlannerEdit.RenameSection("Worship", "Praise")).document.preferences.sections
        assertEquals("Praise", renamed.single().name)
        assertTrue(apply(PlannerEdit.RemoveSection("Worship")).document.preferences.sections.isEmpty())
    }

    @Test
    fun `an edit says which service it is about, when it is about one`() {
        assertEquals("svc", PlannerEdit.RemoveRow("svc", "a").serviceIdOrEmpty())
        assertEquals("svc", PlannerEdit.UpdateService("svc", "2026-09-20", "A", "10:00", "").serviceIdOrEmpty())
        assertEquals("svc", PlannerEdit.DeleteService("svc").serviceIdOrEmpty())
        assertEquals("", PlannerEdit.AddSection("A", "#000000").serviceIdOrEmpty())
    }
}
