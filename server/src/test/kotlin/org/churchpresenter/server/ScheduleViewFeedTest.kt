package org.churchpresenter.server

import org.churchpresenter.core.models.schedule.CueAction
import org.churchpresenter.core.models.schedule.ScheduleItem
import kotlin.test.Test
import kotlin.test.assertEquals

/** What the schedule view page is told about a row -- anyone on the network reads it. */
class ScheduleViewFeedTest {

    private fun row(item: ScheduleItem, state: ScheduleViewState = ScheduleViewState.UPCOMING) =
        scheduleViewRow(ScheduleViewEntry(item, time = null, timeEstimated = false, state = state))

    @Test
    fun `a row carries its kind, title, time and state`() {
        val song = ScheduleItem.SongItem("s", 12, "Amazing Grace", "Hymnal")

        val sent = scheduleViewRow(ScheduleViewEntry(song, "10:05", true, ScheduleViewState.LIVE))

        assertEquals(ScheduleViewRow("song", "12 - Amazing Grace", "10:05", true, "live"), sent)
    }

    @Test
    fun `every kind of row is named`() {
        val kinds = listOf(
            ScheduleItem.BibleVerseItem("b", "John", 3, 16, "text") to "bible",
            ScheduleItem.PictureItem("p", "/x", "Photos", 2) to "pictures",
            ScheduleItem.PresentationItem("d", "/x/a.pptx", "a.pptx", 3, "pptx") to "presentation",
            ScheduleItem.MediaItem("m", "/x/a.mp4", "Clip", "local") to "media",
            ScheduleItem.AnnouncementItem("a", "Coffee") to "announcement",
            ScheduleItem.WebsiteItem("w", "https://example.org", "Notices") to "website",
            ScheduleItem.SceneItem("c", "scene-1", "Welcome") to "scene",
            ScheduleItem.CueItem("q", CueAction.PROJECT) to "cue",
            ScheduleItem.MinistryItem("n", "Prayer") to "ministry",
        )

        kinds.forEach { (item, kind) -> assertEquals(kind, row(item).kind) }
    }

    @Test
    fun `a verse's words are not sent`() {
        val verse = ScheduleItem.BibleVerseItem("b", "John", 3, 16, "SECRET WORDS")

        assertEquals(false, "SECRET" in row(verse).toString())
    }

    @Test
    fun `a website titled by its address sends no title, and a named one its name`() {
        assertEquals("", row(ScheduleItem.WebsiteItem("w", "https://example.org/private?token=1")).title)
        assertEquals("", row(ScheduleItem.WebsiteItem("w", "https://a.test", "www.example.org/x")).title)
        assertEquals(false, "a.test" in row(ScheduleItem.WebsiteItem("w", "https://a.test", "Notices")).toString())
    }

    @Test
    fun `a file row titled by its path sends the file name alone, and by an address nothing`() {
        fun title(name: String) = row(ScheduleItem.MediaItem("m", name, name, "local")).title

        assertEquals("clip.mp4", title("/Users/someone/Videos/clip.mp4"))
        assertEquals("clip.mp4", title("""C:\Users\someone\clip.mp4"""))
        assertEquals("clip.mp4", title("""\\server\share\clip.mp4"""))
        assertEquals("", title("https://youtu.be/abc"))
        assertEquals("Easter film", title("Easter film"))
    }

    @Test
    fun `a cue is titled by its label, or its action, and its payload stays here`() {
        val payload = ScheduleItem.MediaItem("m", "/secret/clip.mp4", "Hidden", "local")

        val labelled = row(ScheduleItem.CueItem("c", CueAction.PROJECT, label = "Offering", payload = payload))
        val bare = row(ScheduleItem.CueItem("c", CueAction.PROJECT, payload = payload))

        assertEquals("Offering", labelled.title)
        assertEquals(CueAction.PROJECT, bare.title)
        assertEquals(false, "secret" in bare.toString() || "Hidden" in bare.toString())
    }

    @Test
    fun `a section keeps its colors`() {
        val sent = row(ScheduleItem.LabelItem("l", "Welcome", "#FFFFFF", "#80203040"))

        assertEquals("section", sent.kind)
        assertEquals("#FFFFFF", sent.textColor)
        assertEquals("#20304080", sent.backgroundColor)
    }

    @Test
    fun `only a color gets through as one`() {
        assertEquals("transparent", cssColor("transparent"))
        assertEquals("", cssColor("red; background:url(https://example.org)"))
        assertEquals("", cssColor("#12345"))
    }
}
