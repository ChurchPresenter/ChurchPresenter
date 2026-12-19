package org.churchpresenter.server

import org.churchpresenter.calendar.model.CalendarDocument
import org.churchpresenter.calendar.model.ItemPreset
import org.churchpresenter.calendar.model.PlannedService
import org.churchpresenter.core.models.schedule.CueAction
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.core.models.songs.SongItem
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What the web planner lists: songs found, presets named without paths, rows as the page draws them. */
class PlannerLibraryTest {

    private val songs = listOf(
        SongItem("12", "Holy, Holy, Holy", "Hymns", lyrics = listOf("\nHoly, holy, holy! Lord God Almighty")),
        SongItem(
            "3",
            "Amazing Grace",
            "Hymns",
            secondaryTitle = "Удивительная благодать",
            lyrics = listOf("how sweet"),
        ),
        SongItem("1", "Here I Am", "Praise"),
    )

    @Test
    fun `songs are found by number, title, other title or words, in order, within a book`() {
        assertEquals(listOf("Hymns::3"), plannerSongs(songs, "3", "").songs.map { it.songId })
        assertEquals(listOf("Hymns::3"), plannerSongs(songs, "благодать", "").songs.map { it.songId })
        assertEquals(listOf("Hymns::3"), plannerSongs(songs, "SWEET", "").songs.map { it.songId })
        assertEquals(listOf("Hymns::3", "Hymns::12"), plannerSongs(songs, "", "Hymns").songs.map { it.songId })

        val all = plannerSongs(songs, "", "")
        assertEquals(listOf("Hymns", "Praise"), all.songbooks)
        assertEquals(3, all.total)
        assertEquals("Holy, holy, holy! Lord God Almighty", all.songs.first { it.number == "12" }.firstLine)
    }

    @Test
    fun `a preset is named by its file, never its path`() {
        val presets = listOf(
            ItemPreset("1", "Deck", ScheduleItem.PresentationItem("p", "/talks/Easter.pptx", "Easter", 10, "pptx")),
            ItemPreset("2", "Walk-in", ScheduleItem.MediaItem("m", "C:\\clips\\walkin.mp4", "Walk-in", "video")),
            ItemPreset("3", "Pics", ScheduleItem.PictureItem("x", "/pics/Lobby", "Lobby", 4)),
            ItemPreset("4", "Note", ScheduleItem.MinistryItem("n", "Offering")),
        )

        val details = plannerPresets(presets).map { it.detail }

        assertEquals(listOf("Easter.pptx", "walkin.mp4", "Lobby", "Offering"), details)
    }

    @Test
    fun `rows go to the page with their kind, and what lets the picker open them again`() {
        val service = PlannedService(
            id = "s",
            date = "2026-09-20",
            name = "Sunday",
            startTime = "10:00",
            items = listOf(
                ScheduleItem.LabelItem("l", "Worship", "#FFFFFF", "#336699"),
                ScheduleItem.SongItem("a", 3, "Amazing Grace", "Hymns", songId = "Hymns::3"),
                ScheduleItem.SongItem("b", 0, "Untitled", "Loose"),
                ScheduleItem.BibleVerseItem(
                    id = "v",
                    bookName = "John",
                    chapter = 3,
                    verseNumber = 16,
                    verseText = "",
                    bookId = 43,
                    displayText = "John 3:16",
                ),
                ScheduleItem.MinistryItem("m", "Offering", "Ushers"),
                ScheduleItem.CueItem(id = "c", action = CueAction.BLANK, absoluteTime = "09:55", enabled = false),
            ),
            plannedSeconds = mapOf("a" to 240),
            unresolvedRows = mapOf("b" to "song"),
        )

        val rows = CalendarDocument(services = listOf(service))
            .plannerServices("2026-09-01", "2026-09-30").single().rows

        assertEquals(listOf("section", "song", "song", "bible", "ministry", "cue"), rows.map { it.kind })
        assertEquals("#336699", rows[0].color)
        assertEquals("Hymns · 3", rows[1].subtitle)
        assertEquals(240, rows[1].plannedSeconds)
        assertEquals("Loose", rows[2].subtitle)
        assertEquals("song", rows[2].unresolved)
        assertEquals(43, rows[3].bookId)
        assertEquals("Ushers", rows[4].subtitle)
        assertEquals("09:55", rows[5].cueAt)
        assertEquals(false, rows[5].enabled)
        assertTrue(rows[1].clock.isNotEmpty())
    }

    @Test
    fun `only the services in the asked-for dates are sent`() {
        val doc = CalendarDocument(
            services = listOf("2026-08-31", "2026-09-01", "2026-09-30", "2026-10-01").map {
                PlannedService(id = it, date = it, name = "S", startTime = "10:00")
            },
        )

        val sent = doc.plannerServices("2026-09-01", "2026-09-30").map { it.date }

        assertEquals(listOf("2026-09-01", "2026-09-30"), sent)
    }

    private fun spb(title: String) = "##Title: $title\n1 Genesis 1\n-----\nB001C001V001 1 1 1 In the beginning.\n"

    @Test
    fun `Bibles are opened on first use, a few kept open, and a file with no books is skipped`() {
        val folder = createTempDirectory("planner-library").toFile()
        try {
            (1..5).forEach { File(folder, "b$it.spb").writeText(spb("Bible $it")) }
            File(folder, "c-empty.spb").writeText("")
            val library = PlannerLibrary { folder.absolutePath }

            assertEquals("b1", library.bibles().first().title, "unopened, a translation is named after its file")
            (0..4).forEach { assertEquals("Genesis", library.books(it)?.books?.single()?.name) }
            assertEquals("Bible 5", library.bibles()[4].title, "opened, it has its own title")
            assertEquals(null, library.books(5), "an empty file has no books")
            assertEquals("Bible 1", library.books(0)?.bible?.title, "one closed to make room opens again")
        } finally {
            folder.deleteRecursively()
        }
    }

    @Test
    fun `songs with numbers that are not numbers sort after the rest`() {
        val mixed = songs + SongItem("A1", "Lettered", "Hymns")

        assertEquals("A1", plannerSongs(mixed, "", "Hymns").songs.last().number)
    }
}
