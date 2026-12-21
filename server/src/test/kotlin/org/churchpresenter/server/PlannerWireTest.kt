package org.churchpresenter.server

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.churchpresenter.calendar.sync.RemoteRow
import org.churchpresenter.core.models.schedule.RowTiming
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * The web planner's JSON, as the page writes it: every edit it sends reads back as the edit meant,
 * and what the desktop answers keeps the field names the page reads.
 */
class PlannerWireTest {

    private val json = Json {
        encodeDefaults = true
        explicitNulls = false
        ignoreUnknownKeys = true
        classDiscriminator = "type"
    }

    private fun edit(text: String): PlannerEdit = json.decodeFromString(PlannerEdit.serializer(), text)

    @Test
    fun `every service edit reads back with its fields`() {
        val add = assertIs<PlannerEdit.AddService>(
            edit(
                """{"type":"addService","date":"2026-10-04","name":"A","startTime":"10:00",
                "kind":"special","from":"t"}""",
            ),
        )
        assertEquals(
            listOf("2026-10-04", "A", "10:00", "special", "t"),
            listOf(add.date, add.name, add.startTime, add.kind, add.from),
        )
        assertEquals(null, add.expect)

        val update = assertIs<PlannerEdit.UpdateService>(
            edit(
                """{"type":"updateService","serviceId":"s","date":"2026-10-04","name":"B","startTime":"11:00",
                "kind":"sunday","wholeSeries":true,"expect":"e"}""",
            ),
        )
        assertEquals(
            listOf("s", "2026-10-04", "B", "11:00", "sunday", "e"),
            listOf(update.serviceId, update.date, update.name, update.startTime, update.kind, update.expect),
        )
        assertTrue(update.wholeSeries)

        val delete = assertIs<PlannerEdit.DeleteService>(
            edit("""{"type":"deleteService","serviceId":"s","wholeSeries":true,"expect":"e"}"""),
        )
        assertEquals(Triple("s", true, "e"), Triple(delete.serviceId, delete.wholeSeries, delete.expect))

        val copy = assertIs<PlannerEdit.CopyService>(
            edit(
                """{"type":"copyService","serviceId":"s","dates":["2026-10-04"],
                "includeRunOfShow":false,"includeCues":false,"repeat":"weekly"}""",
            ),
        )
        assertEquals(listOf("2026-10-04"), copy.dates)
        assertEquals(listOf(false, false), listOf(copy.includeRunOfShow, copy.includeCues))
        assertEquals("weekly", copy.repeat)

        val template = assertIs<PlannerEdit.SaveTemplate>(
            edit(
                """{"type":"saveTemplate","serviceId":"s","name":"T","includeSections":false,
                "includeItems":false,"includeCues":false}""",
            ),
        )
        val parts = listOf(template.includeSections, template.includeItems, template.includeCues)
        assertEquals(listOf(false, false, false), parts)
        assertEquals("T", template.name)
        assertEquals(
            "t",
            assertIs<PlannerEdit.DeleteTemplate>(
                edit(
                    """{"type":"deleteTemplate",
            "templateId":"t"}""",
                ),
            ).templateId,
        )
    }

    @Test
    fun `every row edit reads back with its service, its row and what it sets`() {
        val rows = """[{"type":"song","id":"r","title":"Song","songId":"Hymns::5"}]"""
        val edits = listOf(
            """{"type":"layOutTimes","serviceId":"s","expect":"e"}""",
            """{"type":"setArmed","serviceId":"s","armed":false,"expect":"e"}""",
            """{"type":"setCueEnabled","serviceId":"s","rowId":"c","enabled":false,"expect":"e"}""",
            """{"type":"addRows","serviceId":"s","rows":$rows,"at":2,"expect":"e"}""",
            """{"type":"replaceRow","serviceId":"s","rowId":"r","rows":$rows,"expect":"e"}""",
            """{"type":"removeRow","serviceId":"s","rowId":"r","expect":"e"}""",
            """{"type":"moveRow","serviceId":"s","from":1,"to":0,"expect":"e"}""",
            """{"type":"setPlannedSeconds","serviceId":"s","rowId":"r","seconds":90,"expect":"e"}""",
            """{"type":"setTiming","serviceId":"s","rowId":"r","timing":{"startAt":"10:05","repeats":2},
                "expect":"e"}""",
        ).map(::edit)

        edits.forEach { assertEquals("s", (it as PlannerEdit.RowEdit).serviceId, "$it") }
        edits.forEach { assertEquals("e", it.expect, "$it") }
        assertEquals(false, (edits[1] as PlannerEdit.SetArmed).armed)
        assertEquals("c" to false, (edits[2] as PlannerEdit.SetCueEnabled).let { it.rowId to it.enabled })
        assertEquals(2, (edits[3] as PlannerEdit.AddRows).at)
        assertIs<RemoteRow.Song>((edits[3] as PlannerEdit.AddRows).rows.single())
        assertEquals("r", (edits[4] as PlannerEdit.ReplaceRow).rowId)
        assertEquals(1, (edits[4] as PlannerEdit.ReplaceRow).rows.size)
        assertEquals("r", (edits[5] as PlannerEdit.RemoveRow).rowId)
        assertEquals(1 to 0, (edits[6] as PlannerEdit.MoveRow).let { it.from to it.to })
        assertEquals("r" to 90, (edits[7] as PlannerEdit.SetPlannedSeconds).let { it.rowId to it.seconds })
        assertEquals(RowTiming(startAt = "10:05", repeats = 2), (edits[8] as PlannerEdit.SetTiming).timing)
        assertEquals("r", (edits[8] as PlannerEdit.SetTiming).rowId)
    }

    @Test
    fun `every section edit reads back`() {
        val add = assertIs<PlannerEdit.AddSection>(edit("""{"type":"addSection","name":"W","color":"#111111"}"""))
        val colour = assertIs<PlannerEdit.SetSectionColor>(
            edit("""{"type":"setSectionColor","name":"W","color":"#222222"}"""),
        )
        val rename = assertIs<PlannerEdit.RenameSection>(edit("""{"type":"renameSection","from":"W","to":"X"}"""))
        val remove = assertIs<PlannerEdit.RemoveSection>(edit("""{"type":"removeSection","name":"X"}"""))

        assertEquals(
            listOf("W", "#111111", "W", "#222222", "W", "X", "X"),
            listOf(add.name, add.color, colour.name, colour.color, rename.from, rename.to, remove.name),
        )
    }

    @Test
    fun `what the desktop answers keeps the names the page reads`() {
        val calendar = PlannerCalendarResponse(
            services = listOf(
                PlannerService(
                    "s", "2026-09-20", "Sunday", "10:00", "sunday", true, "", "", "t",
                    listOf(PlannerRow("r", "song", "Song", plannedSeconds = 60, timing = RowTiming(), clock = "10:00")),
                    60,
                ),
            ),
            templates = listOf(PlannerTemplate("t", "Morning", "sunday", "10:00")),
            sections = listOf(PlannerSection("Worship", "#111111")),
            use24HourClock = true,
            defaultStartTime = "10:00",
            canEdit = true,
        )
        val text = json.encodeToString(PlannerCalendarResponse.serializer(), calendar)
        listOf("\"services\"", "\"rows\"", "\"plannedTotalSeconds\"", "\"clockExact\"", "\"templates\"", "\"canEdit\"")
            .forEach { assertTrue(it in text, it) }
        assertEquals(calendar, json.decodeFromString(PlannerCalendarResponse.serializer(), text))

        val kjv = PlannerBible(0, "KJV", "KJV")
        val others = listOf(
            json.encodeToString(
                PlannerSongsResponse.serializer(),
                PlannerSongsResponse(listOf("Hymns"), listOf(PlannerSongHit("Hymns::5", "5", "S", "Hymns", "l")), 1),
            ),
            json.encodeToString(
                PlannerBibleBooksResponse.serializer(),
                PlannerBibleBooksResponse(kjv, listOf(PlannerBibleBook(1, "Genesis", 50))),
            ),
            json.encodeToString(
                PlannerChapterResponse.serializer(),
                PlannerChapterResponse(kjv, 1, "Genesis", 1, listOf(PlannerVerse(1, "In"))),
            ),
            json.encodeToString(
                ListSerializer(PlannerPreset.serializer()),
                listOf(PlannerPreset("p", "Loop", "pictures", "Lobby")),
            ),
            json.encodeToString(PlannerEditReply.serializer(), PlannerEditReply(serviceId = "s")),
            json.encodeToString(PlannerConnectBody.serializer(), PlannerConnectBody("Office PC")),
        )
        val names = listOf("firstLine", "chapters", "verses", "detail", "serviceId", "deviceName")
        names.zip(others).forEach { (name, body) ->
            assertTrue("\"$name\"" in body, body)
        }
        val body = json.decodeFromString(PlannerConnectBody.serializer(), """{"deviceName":"Office PC"}""")
        assertEquals("Office PC", body.deviceName)
    }
}
