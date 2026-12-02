@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.schedule

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.v2.runComposeUiTest
import org.churchpresenter.showcontrol.Action
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** What the newer steps say on a row's chip, and the clock and seek text the media steps use. */
class RowActionStepDetailTest {

    private val choices = ActionChoices(
        bibles = listOf(BibleChoice("kjv.spb", "KJV")),
        songLanguages = listOf("English", "Russian"),
    )

    private fun details(actions: List<Action>): List<String> {
        var shown = emptyList<String>()
        runComposeUiTest {
            setContent {
                CompositionLocalProvider(LocalActionChoices provides choices, LocalTwentyFourHourClock provides true) {
                    shown = actions.map { actionDetail(it, emptyList()) }
                }
            }
            waitForIdle()
        }
        return shown
    }

    @Test
    fun `Bible, song, picture and presentation steps name what they set`() {
        val playback = Action.PlaySlideshow(loop = true, interval = 5.0, transitionMs = 500, animation = "FADE")
        assertEquals(
            listOf(
                "KJV → old.spb", "grace", "John 3:16", "12", "love", "Russian → 3", "All songbooks", "Psalms",
                "Easter", "Easter", "talk.pptx", "a.pdf", "3", "7", "5 s · 500 ms · Fade · Loop on",
                "2.5 s · Loop off", "", "On", "Toggle", "Bible", "NOPE",
            ),
            details(
                listOf(
                    Action.BibleOrder(listOf("kjv.spb", "old.spb")), Action.SearchBible("grace"),
                    Action.ShowPassage("John 3:16"), Action.ShowSong("12"), Action.SearchSongs("love"),
                    Action.SongLanguageOrder(listOf(1, 2)), Action.FilterSongbook(""), Action.FilterSongbook("Psalms"),
                    Action.OpenPictures("/pics/Easter/"), Action.ShowPictures("C:\\pics\\Easter"),
                    Action.OpenPresentation("/decks/talk.pptx"), Action.ShowPresentation("a.pdf"),
                    Action.ShowPicture(2), Action.GoToSlide(6), playback,
                    Action.PlayPresentation(loop = false, interval = 2.5), Action.PlaySlideshow(animation = "ODD"),
                    Action.PresentationBlank(on = true), Action.PresentationLoop(), Action.SelectTab("BIBLE"),
                    Action.SelectTab("NOPE"),
                ),
            ),
        )
    }

    @Test
    fun `media, announcement and wait steps name what they set`() {
        assertEquals(
            listOf(
                "intro.mp4", "song.mp3", "1:30", "+10 s", "-5.5 s", "40%", "On", "Off", "Toggle", "Fill", "ODD",
                "Welcome", "#FF0000", "None", "#112233", "#FF000000", "Top Left", "Odd", "Fade", "3", "30 s", "8.5 s",
                "Arial · 24", "", "10:30", "Ready?", "Until stopped", "3 times", "",
            ),
            details(
                listOf(
                    Action.OpenMedia("/m/intro.mp4"), Action.ShowMedia("song.mp3"), Action.MediaSeek(90.0),
                    Action.MediaSeek(10.0, relative = true), Action.MediaSeek(-5.5, relative = true),
                    Action.MediaVolume(40), Action.MediaMute(on = true), Action.MediaSubtitles(on = false),
                    Action.MediaLoop(), Action.MediaScale("FILL"), Action.MediaScale("ODD"),
                    Action.ShowAnnouncement("Welcome"), Action.AnnouncementTextColor("#FF0000"),
                    Action.AnnouncementBackground(), Action.AnnouncementBackground("#112233"),
                    Action.AnnouncementBackground("#FF000000"),
                    Action.AnnouncementPosition("Top Left"), Action.AnnouncementAlignment("Odd"),
                    Action.AnnouncementAnimation("FADE"), Action.AnnouncementLoops(3), Action.AnnouncementShowFor(30),
                    Action.AnnouncementSpeed(8.5), Action.AnnouncementFont("Arial", 24), Action.AnnouncementFont(),
                    Action.WaitUntil("10:30"), Action.WaitForOperator("Ready?"), Action.Repeat(0), Action.Repeat(3),
                    Action.WaitForMediaEnd,
                ),
            ),
        )
    }

    @Test
    fun `an announcement detail of another step is blank, as is a playback that keeps every setting`() {
        var shown: List<String> = emptyList()
        runComposeUiTest {
            setContent { shown = listOf(announcementDetail(Action.ClearAll), playbackSummary(Playback())) }
            waitForIdle()
        }
        assertEquals(listOf("", ""), shown)
    }

    @Test
    fun `a wait until time reads on the clock asked for, and as typed when it is not a time`() {
        assertEquals("18:30", timeOfDayText("6:30 pm", twentyFourHour = true, Locale.US))
        assertEquals("6:30 PM", timeOfDayText("18:30", twentyFourHour = false, Locale.US))
        assertEquals("6:30:15 AM", timeOfDayText("06:30:15", twentyFourHour = false, Locale.US))
        assertEquals("07:05:09", timeOfDayText("7:05:09", twentyFourHour = true, Locale.US))
        assertEquals("soon", timeOfDayText("soon", twentyFourHour = true, Locale.US))
    }

    @Test
    fun `a clock reads minutes and hours, and reads back what it shows`() {
        assertEquals("0:00", clockText(-5.0))
        assertEquals("1:30", clockText(90.4))
        assertEquals("1:02:05", clockText(3725.0))
        assertEquals(3725.0, parseClock(" 1:02:05 "))
        assertEquals(90.0, parseClock("90"))
        assertNull(parseClock("1:2:3:4"))
        assertNull(parseClock("1:"))
        assertNull(parseClock("a:10"))
    }

    @Test
    fun `every kind has its own hint, and only preview, take, messages and props are dev only`() {
        assertEquals(ActionKind.entries.size, ActionKind.entries.map { it.hint }.toSet().size)
        assertEquals(
            setOf(ActionKind.TAKE, ActionKind.PREVIEW, ActionKind.MESSAGE, ActionKind.PROP),
            ActionKind.entries.filter { it.devOnly }.toSet(),
        )
    }

    @Test
    fun `a path is named by its last part`() {
        assertEquals("Easter", pathName("/pics/Easter/"))
        assertEquals("b.pptx", pathName("C:\\a\\b.pptx"))
        assertEquals("", pathName(""))
    }
}
