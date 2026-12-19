package org.churchpresenter.calendar.model

import org.churchpresenter.core.models.schedule.CueAction
import org.churchpresenter.core.models.schedule.RowTiming
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.core.models.schedule.TimerModes
import java.time.Instant
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** The edits the Calendar Manager window and the web planner share, as functions of the document. */
class CalendarEditsTest {

    private fun song(id: String) = ScheduleItem.SongItem(id = id, songNumber = 1, title = "Song $id", songbook = "")
    private fun label(id: String) = ScheduleItem.LabelItem(id, "Worship", "#FFFFFF", "#336699")
    private fun cue(id: String) = ScheduleItem.CueItem(id = id, action = CueAction.BLANK)
    private fun timer(id: String) = ScheduleItem.AnnouncementItem(
        id = id,
        text = "",
        isTimer = true,
        timerMode = TimerModes.DURATION,
    )

    private fun service(id: String = "svc", items: List<ScheduleItem> = listOf(song("a"), song("b"))) = PlannedService(
        id = id,
        date = "2026-09-20",
        name = "Sunday",
        startTime = "10:00",
        items = items,
        plannedSeconds = mapOf("a" to 240),
    )

    private val doc = CalendarDocument(services = listOf(service()))
    private val ids = generateSequence(1) { it + 1 }.map { "id$it" }.iterator()
    private val nextId: () -> String = { ids.next() }

    // ── Services ──────────────────────────────────────────────────────────

    @Test
    fun `a blank service is added on its day, armed as the preferences say`() {
        val added = CalendarDocument(preferences = CalendarPreferences(armByDefault = false))
            .addingService(
                "Evening",
                "18:30",
                ServiceKind.MIDWEEK,
                ServiceTemplate.Blank,
                LocalDate.of(2026, 9, 23),
                nextId,
            )

        assertEquals("id1", added.service.id)
        assertEquals("2026-09-23", added.service.date)
        assertEquals("midweek", added.service.kind)
        assertFalse(added.service.armed)
        assertEquals(listOf(added.service), added.document.services)
    }

    @Test
    fun `a copy and a saved template give their rows new ids, keeping the estimates`() {
        val template = SavedTemplate("t", "Morning", "10:00", "sunday", listOf(song("x")), mapOf("x" to 60))
        listOf(ServiceTemplate.CopyOf(service()), ServiceTemplate.Saved(template)).forEach { from ->
            val added = doc.addingService("New", "10:00", ServiceKind.SUNDAY, from, LocalDate.of(2026, 9, 27))
            val rows = added.service.items
            assertTrue(rows.none { it.id in setOf("a", "b", "x") }, "$from")
            assertEquals(added.service.plannedSeconds.keys, setOf(rows.first().id), "$from")
        }
    }

    @Test
    fun `the Schedule's rows keep their ids unless another service holds one`() {
        val added = doc.addingService(
            "Live",
            "10:00",
            ServiceKind.SUNDAY,
            ServiceTemplate.FromSchedule(listOf(song("a"), song("fresh"))),
            LocalDate.of(2026, 9, 27),
        )

        assertNotEquals("a", added.service.items[0].id)
        assertEquals("fresh", added.service.items[1].id)
    }

    @Test
    fun `an edit moves the service's pinned rows, and the series follows by name`() {
        val series = listOf(
            service("one").copy(seriesId = "s", timing = mapOf("a" to RowTiming(startAt = "09:50"))),
            service("two").copy(seriesId = "s", date = "2026-09-27"),
        )
        val document = CalendarDocument(services = series)

        val edited = document.editingService(series[0].copy(name = "Late", startTime = "11:00"), wholeSeries = true)

        assertEquals("10:50", edited.service.timing["a"]?.startAt)
        assertEquals("Late", edited.document.serviceById("two")?.name)
        assertEquals("11:00", edited.document.serviceById("two")?.startTime)
    }

    @Test
    fun `an edit to a service not yet stored is stored as it is`() {
        val fresh = service("new")

        assertEquals(fresh, CalendarDocument().editingService(fresh).service)
    }

    @Test
    fun `a delete takes the service, or its whole series, and nothing for an unknown one`() {
        val document = CalendarDocument(
            services = listOf(
                service("one").copy(seriesId = "s"),
                service("two").copy(seriesId = "s"),
                service("three"),
            ),
        )
        val at = Instant.parse("2026-09-01T00:00:00Z")

        assertEquals(listOf("one"), document.idsToDelete("one"))
        assertEquals(listOf("one", "two"), document.idsToDelete("one", wholeSeries = true))
        assertEquals(listOf("three"), document.idsToDelete("three", wholeSeries = true))
        assertEquals(emptyList(), document.idsToDelete("gone"))
        val left = document.deletingService("one", wholeSeries = true, at = at).services
        assertEquals(listOf("three"), left.map { it.id })
    }

    @Test
    fun `a copy lands on every date, as a series when it repeats`() {
        val dates = listOf(LocalDate.of(2026, 9, 27), LocalDate.of(2026, 10, 4))

        val copied = doc.copyingService(
            service(),
            dates,
            includeRunOfShow = true,
            includeCues = true,
            ServiceRepeat.WEEKLY,
            nextId,
        )

        val copies = copied.services.filter { it.id != "svc" }
        assertEquals(listOf("2026-09-27", "2026-10-04"), copies.map { it.date })
        val seriesId = copied.serviceById("svc")?.seriesId.orEmpty()
        assertTrue(seriesId.isNotEmpty())
        assertTrue(copies.all { it.seriesId == seriesId && it.repeat == "weekly" })
    }

    @Test
    fun `a copy keeps an existing series, and can leave the rows or the cues behind`() {
        val inSeries = service(items = listOf(song("a"), cue("c"))).copy(seriesId = "s")
        val document = CalendarDocument(services = listOf(inSeries))
        val day = listOf(LocalDate.of(2026, 9, 27))

        val cuesOnly = document.copyingService(
            inSeries,
            day,
            includeRunOfShow = false,
            includeCues = true,
            ServiceRepeat.WEEKLY,
        )
        val rowsOnly = document.copyingService(inSeries, day, includeRunOfShow = true, includeCues = false)

        assertTrue(cuesOnly.services.last().items.single() is ScheduleItem.CueItem)
        assertEquals("s", cuesOnly.services.last().seriesId)
        assertTrue(rowsOnly.services.last().items.single() is ScheduleItem.SongItem)
        assertEquals("", rowsOnly.services.last().seriesId)
        val none = document.copyingService(inSeries, emptyList(), includeRunOfShow = true, includeCues = true)
        assertSame(document, none)
    }

    @Test
    fun `a template keeps the parts asked for, and replaces one of the same name`() {
        val full = service(items = listOf(label("l"), song("a"), cue("c")))
        val first = doc.savingTemplate(full, " Morning ", newId = nextId)
        val again = first.savingTemplate(full, "morning", TemplateParts(sections = true, items = false, cues = false))

        val template = again.templates.single()
        assertEquals("id1", template.id)
        assertEquals("morning", template.name)
        assertTrue(template.items.single() is ScheduleItem.LabelItem)
        assertEquals(3, first.templates.single().items.size)
        assertSame(doc, doc.savingTemplate(full, "  "))
    }

    @Test
    fun `laying out times reaches a stored service only`() {
        assertSame(doc, doc.layingOutTimes("gone"))
        assertEquals(doc.serviceById("svc")?.withTimesLaidOut(), doc.layingOutTimes("svc").serviceById("svc"))
    }

    // ── Rows ──────────────────────────────────────────────────────────────

    private fun rows(document: CalendarDocument) = document.serviceById("svc")?.items?.map { it.id }

    @Test
    fun `rows go in at a place, clamped, or at the end`() {
        assertEquals(listOf("n", "a", "b"), rows(doc.addingRows("svc", listOf(song("n")), at = -3)))
        assertEquals(listOf("a", "n", "b"), rows(doc.addingRows("svc", listOf(song("n")), at = 1)))
        assertEquals(listOf("a", "b", "n"), rows(doc.addingRows("svc", listOf(song("n")))))
        assertSame(doc, doc.addingRows("gone", listOf(song("n"))))
    }

    @Test
    fun `a replaced row drops its estimate, a corrected one keeps it`() {
        val replaced = doc.replacingRow("svc", "a", listOf(song("n")))
        val corrected = doc.correctingRow("svc", song("a").copy(title = "Fixed"))

        assertEquals(listOf("n", "b"), rows(replaced))
        assertEquals(emptyMap(), replaced.serviceById("svc")?.plannedSeconds)
        assertEquals("Fixed", (corrected.serviceById("svc")?.items?.first() as ScheduleItem.SongItem).title)
        assertEquals(240, corrected.serviceById("svc")?.plannedSeconds?.get("a"))
        assertSame(doc, doc.replacingRow("svc", "gone", listOf(song("n"))))
        assertSame(doc, doc.correctingRow("svc", song("gone")))
    }

    @Test
    fun `a removed row takes its estimate, and a move ignores a row that is not there`() {
        val removed = doc.removingRow("svc", "a")

        assertEquals(listOf("b"), rows(removed))
        assertEquals(emptyMap(), removed.serviceById("svc")?.plannedSeconds)
        assertEquals(listOf("b", "a"), rows(doc.movingRow("svc", 0, 9)))
        assertSame(doc, doc.movingRow("svc", 5, 0))
    }

    @Test
    fun `a planned length is an estimate, except on a duration timer where it is the timer`() {
        val withTimer = doc.addingRows("svc", listOf(timer("t")))

        val set = withTimer.settingPlannedSeconds("svc", "t", 600).serviceById("svc")!!
        val cleared = doc.settingPlannedSeconds("svc", "a", null).serviceById("svc")!!

        assertEquals(600, set.plannedSeconds["t"])
        assertNotEquals(timer("t"), set.items.last())
        assertEquals(emptyMap(), cleared.plannedSeconds)
    }

    @Test
    fun `a default timing is dropped, any other is kept`() {
        val timed = doc.settingRowTiming("svc", "a", RowTiming(startAt = "10:15"))

        assertEquals("10:15", timed.serviceById("svc")?.timing?.get("a")?.startAt)
        assertEquals(emptyMap(), timed.settingRowTiming("svc", "a", RowTiming()).serviceById("svc")?.timing)
    }

    @Test
    fun `a cue is ticked in place, and arming reaches the service`() {
        val document = CalendarDocument(services = listOf(service(items = listOf(cue("c"), song("a")))))

        val skipped = document.settingCueEnabled("svc", "c", enabled = false)

        assertEquals(false, (skipped.serviceById("svc")?.items?.first() as ScheduleItem.CueItem).enabled)
        assertSame(document, document.settingCueEnabled("svc", "a", enabled = false))
        assertEquals(false, document.settingArmed("svc", armed = false).serviceById("svc")?.armed)
    }

    // ── Sections ──────────────────────────────────────────────────────────

    @Test
    fun `sections are added once by name, recoloured, renamed and removed`() {
        val base = CalendarDocument(
            preferences = CalendarPreferences(sections = listOf(SectionStyle("Worship", "#111111"))),
        )

        val added = base.addingSection(" Prayer ", "#222222")
        assertEquals(listOf("Worship", "Prayer"), added.preferences.sections.map { it.name })
        assertSame(base, base.addingSection("worship", "#333333"))
        assertSame(base, base.addingSection(" ", "#333333"))

        assertEquals("#999999", base.settingSectionColor("Worship", "#999999").preferences.sections.single().colorHex)
        assertEquals("Praise", base.renamingSection("Worship", " Praise ").preferences.sections.single().name)
        assertSame(added, added.renamingSection("Worship", "prayer"))
        assertSame(base, base.renamingSection("Worship", ""))
        assertEquals(emptyList(), base.removingSection("Worship").preferences.sections)
    }
}
