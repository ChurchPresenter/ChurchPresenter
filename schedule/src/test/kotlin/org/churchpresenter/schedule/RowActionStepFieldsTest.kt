@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.schedule

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.showcontrol.Action
import kotlin.test.Test
import kotlin.test.assertEquals

/** The step editors for Bible, song, picture, presentation, media, announcement and wait steps. */
class RowActionStepFieldsTest {

    private val song = ScheduleItem.SongItem("s1", 1, "Amazing Grace", "Hymns", "Hymns::1")

    private val choices = ActionChoices(
        bibles = listOf(BibleChoice("kjv.spb", "KJV"), BibleChoice("rst.spb", "RST"), BibleChoice("nkjv.spb", "NKJV")),
        songbooks = listOf("Hymns", "Psalms"),
        songLanguages = listOf("English", "Russian", "Ukrainian"),
    )

    private class Seen {
        var saved: List<Action>? = null
    }

    private fun editor(
        actions: List<Action>,
        devMode: Boolean = false,
        block: ComposeUiTest.(Seen) -> Unit,
    ) = runComposeUiTest {
        val seen = Seen()
        setContent {
            CompositionLocalProvider(LocalShowControlDevMode provides devMode) {
                MaterialTheme {
                    Box(Modifier.size(900.dp, 1400.dp)) {
                        RowActionsDialogContent(song, actions, listOf(song), choices, { seen.saved = it }, {})
                    }
                }
            }
        }
        block(seen)
    }

    private fun ComposeUiTest.save(seen: Seen): List<Action> {
        onNodeWithTag(ROW_ACTIONS_SAVE_TAG).performClick()
        waitForIdle()
        return checkNotNull(seen.saved)
    }

    /** Opens [field]'s menu and picks [option] -- the menu's entry, the last node with that text. */
    private fun ComposeUiTest.pick(field: String, option: String) {
        onNodeWithTag(rowActionFieldTag(field)).performClick()
        waitForIdle()
        onAllNodes(hasText(option)).onLast().performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.type(field: String, text: String) {
        onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(rowActionFieldTag(field))))
            .performTextReplacement(text)
        waitForIdle()
    }

    @Test
    fun `a Bible order adds, moves and takes out translations`() =
        editor(listOf(Action.BibleOrder(listOf("kjv.spb")))) { seen ->
            pick("Bible 2", "RST")
            assertEquals(listOf(Action.BibleOrder(listOf("kjv.spb", "rst.spb"))), save(seen))
            pick("Bible 1", "RST")
            assertEquals(listOf(Action.BibleOrder(listOf("rst.spb", "kjv.spb"))), save(seen))
            pick("Bible 1", "None")
            assertEquals(listOf(Action.BibleOrder(listOf("kjv.spb"))), save(seen))
        }

    @Test
    fun `a full Bible order offers no further place`() =
        editor(listOf(Action.BibleOrder((1..6).map { "b$it.spb" }))) {
            onNodeWithTag(rowActionFieldTag("Bible 6")).assertExists()
            onNodeWithTag(rowActionFieldTag("Bible 7")).assertDoesNotExist()
        }

    @Test
    fun `a place is put where it is picked, taken from where it was`() {
        assertEquals(listOf("a", "c"), placedAt(listOf("a", "b", "c"), 1, ""))
        assertEquals(listOf("c", "a"), placedAt(listOf("a", "b", "c"), 1, "a"))
        assertEquals(listOf("a", "b"), placedAt(listOf("a"), 1, "b"))
        assertEquals(listOf("a", "b"), placedAt(listOf("a", "b"), 4, ""))
    }

    @Test
    fun `a song language order and a songbook are picked by name`() = editor(
        listOf(Action.SongLanguageOrder(listOf(0)), Action.FilterSongbook("")),
    ) { seen ->
        onNodeWithText("All songbooks").assertExists()
        pick("Language 2", "Ukrainian")
        pick("Songbook", "Psalms")
        assertEquals(listOf(Action.SongLanguageOrder(listOf(0, 2)), Action.FilterSongbook("Psalms")), save(seen))
        pick("Language 1", "None")
        pick("Songbook", "All songbooks")
        assertEquals(listOf(Action.SongLanguageOrder(listOf(2)), Action.FilterSongbook("")), save(seen))
    }

    @Test
    fun `every song language set offers no further place`() =
        editor(listOf(Action.SongLanguageOrder(listOf(0, 1, 2)))) {
            onNodeWithTag(rowActionFieldTag("Language 3")).assertExists()
            onNodeWithTag(rowActionFieldTag("Language 4")).assertDoesNotExist()
        }

    @Test
    fun `typed Bible, song and wait steps keep what is typed`() = editor(
        listOf(
            Action.SearchBible(), Action.ShowPassage(), Action.ShowSong(), Action.WaitUntil(),
            Action.WaitForOperator(), Action.Repeat(),
        ),
    ) { seen ->
        type("Search", "grace")
        type("Passage", "John 3:16")
        type("Song number or title", "12")
        type("Time", " 10:30 ")
        type("Note to operator", "Ready?")
        type("Times (0 = until stopped)", "x")
        type("Times (0 = until stopped)", "4")
        assertEquals(
            listOf(
                Action.SearchBible("grace"), Action.ShowPassage("John 3:16"), Action.ShowSong("12"),
                Action.WaitUntil("10:30"), Action.WaitForOperator("Ready?"), Action.Repeat(4),
            ),
            save(seen),
        )
    }

    @Test
    fun `a song search is typed`() = editor(listOf(Action.SearchSongs())) { seen ->
        type("Search", "love")
        assertEquals(listOf(Action.SearchSongs("love")), save(seen))
    }

    @Test
    fun `picture steps take a folder, a picture counted from one, and a slideshow's playback`() = editor(
        listOf(Action.OpenPictures(), Action.ShowPicture(), Action.PlaySlideshow()),
    ) { seen ->
        onNodeWithText("Browse...").assertExists()
        type("Folder", "/pics/Easter")
        type("Picture", "3")
        pick("Loop", "On")
        type("Seconds a picture", "5")
        type("Transition (ms)", "500")
        pick("Animation", "Slide Left")
        assertEquals(
            listOf(
                Action.OpenPictures("/pics/Easter"), Action.ShowPicture(2),
                Action.PlaySlideshow(loop = true, interval = 5.0, transitionMs = 500, animation = "SLIDE_LEFT"),
            ),
            save(seen),
        )
        type("Seconds a picture", "0")
        type("Transition (ms)", "")
        pick("Animation", "As set in the tab")
        pick("Loop", "As set in the tab")
        assertEquals(Action.PlaySlideshow(), save(seen)[2])
    }

    @Test
    fun `a slideshow shown from a folder takes its folder`() = editor(listOf(Action.ShowPictures())) { seen ->
        type("Folder", "/pics")
        assertEquals(listOf(Action.ShowPictures("/pics")), save(seen))
    }

    @Test
    fun `presentation steps take a deck, a slide, playback, blank and loop`() = editor(
        listOf(
            Action.OpenPresentation(), Action.GoToSlide(), Action.PlayPresentation(),
            Action.PresentationBlank(), Action.PresentationLoop(),
        ),
    ) { seen ->
        type("Presentation", "/decks/talk.pptx")
        type("Slide", "7")
        type("Seconds a slide", "2.5")
        pick("Blank", "On")
        pick("Loop", "Off")
        assertEquals(
            listOf(
                Action.OpenPresentation("/decks/talk.pptx"), Action.GoToSlide(6),
                Action.PlayPresentation(interval = 2.5), Action.PresentationBlank(on = true),
                Action.PresentationLoop(on = false),
            ),
            save(seen),
        )
    }

    @Test
    fun `a deck shown live takes its file`() = editor(listOf(Action.ShowPresentation())) { seen ->
        type("Presentation", "/decks/a.pdf")
        assertEquals(listOf(Action.ShowPresentation("/decks/a.pdf")), save(seen))
    }

    @Test
    fun `media steps take a file, a time, a volume, switches and a scale`() = editor(
        listOf(
            Action.OpenMedia(), Action.MediaSeek(), Action.MediaVolume(), Action.MediaMute(),
            Action.MediaSubtitles(), Action.MediaLoop(), Action.MediaScale(),
        ),
    ) { seen ->
        type("Media file", "/media/intro.mp4")
        type("Time (1:30 or seconds)", "1:")
        assertEquals(Action.MediaSeek(), save(seen)[1], "half a time is not a time")
        type("Time (1:30 or seconds)", "1:30")
        type("Volume (0–100)", "abc")
        type("Volume (0–100)", "150")
        pick("Mute", "On")
        pick("Subtitles", "Off")
        pick("Loop", "On")
        pick("Scale", "Stretch")
        assertEquals(
            listOf(
                Action.OpenMedia("/media/intro.mp4"), Action.MediaSeek(90.0), Action.MediaVolume(100),
                Action.MediaMute(on = true), Action.MediaSubtitles(on = false), Action.MediaLoop(on = true),
                Action.MediaScale("STRETCH"),
            ),
            save(seen),
        )
    }

    @Test
    fun `a skip goes either way, and a shown file is typed`() =
        editor(listOf(Action.MediaSeek(10.0, relative = true), Action.ShowMedia())) { seen ->
            type("Seconds (negative goes back)", "-")
            type("Seconds (negative goes back)", "-5")
            type("Media file", "/media/song.mp3")
            assertEquals(
                listOf(Action.MediaSeek(-5.0, relative = true), Action.ShowMedia("/media/song.mp3")),
                save(seen),
            )
        }

    @Test
    fun `a seek field shows its own step's time once the steps move`() =
        editor(listOf(Action.MediaSeek(30.0), Action.MediaSeek(90.0))) { seen ->
            onAllNodes(hasContentDescription("Move Down"))[0].performClick()
            waitForIdle()
            onNode(hasText("1:30") and hasAnyAncestor(hasTestTag(rowActionCardTag(0)))).assertExists()
            onNode(hasText("0:30") and hasAnyAncestor(hasTestTag(rowActionCardTag(1)))).assertExists()
            assertEquals(listOf(Action.MediaSeek(90.0), Action.MediaSeek(30.0)), save(seen))
        }

    @Test
    fun `announcement steps take text, a color, a place, a motion and timings`() = editor(
        listOf(
            Action.ShowAnnouncement(), Action.AnnouncementTextColor(), Action.AnnouncementPosition(),
            Action.AnnouncementAlignment(), Action.AnnouncementAnimation(), Action.AnnouncementLoops(),
            Action.AnnouncementShowFor(), Action.AnnouncementSpeed(),
        ),
    ) { seen ->
        type("Text (blank keeps the tab's)", "Welcome")
        type("Color", "#zz")
        type("Color", "#ff8800")
        pick("Position", "Top Left")
        pick("Alignment", "Right")
        pick("Animation", "Fade")
        type("Loops (0 = until cleared)", "150")
        type("Seconds (0 = until cleared)", "30")
        type("Seconds a pass", "0")
        type("Seconds a pass", "8.5")
        assertEquals(
            listOf(
                Action.ShowAnnouncement("Welcome"), Action.AnnouncementTextColor("#FF8800"),
                Action.AnnouncementPosition("Top Left"), Action.AnnouncementAlignment("Right"),
                Action.AnnouncementAnimation("FADE"), Action.AnnouncementLoops(99),
                Action.AnnouncementShowFor(30), Action.AnnouncementSpeed(8.5),
            ),
            save(seen),
        )
    }

    @Test
    fun `a text color is picked from the swatch`() = editor(listOf(Action.AnnouncementTextColor("#123456"))) { seen ->
        onNode(hasContentDescription("Pick color")).performClick()
        waitForIdle()
        onNodeWithText("Choose Color").assertExists()
        onNodeWithText("OK").performClick()
        waitForIdle()
        onNodeWithText("Choose Color").assertDoesNotExist()
        assertEquals(listOf(Action.AnnouncementTextColor("#123456")), save(seen))
    }

    @Test
    fun `a background is cleared with None, and picking a color again opens the picker`() =
        editor(listOf(Action.AnnouncementBackground("#112233"))) { seen ->
            pick("", "None")
            assertEquals(listOf(Action.AnnouncementBackground("#00000000")), save(seen))
            pick("", "Pick color")
            onNodeWithText("Choose Color").assertExists()
            onNodeWithText("OK").performClick()
            waitForIdle()
            assertEquals(listOf(Action.AnnouncementBackground("#000000")), save(seen))
            pick("", "Pick color")
            onNodeWithText("Choose Color").assertDoesNotExist()
        }

    @Test
    fun `an announcement font sets a face, a size and each style, or keeps the tab's`() =
        editor(listOf(Action.AnnouncementFont())) { seen ->
            type("Font (blank keeps)", "Arial")
            type("Size (blank keeps)", "24")
            pick("Bold", "On")
            pick("Italic", "Off")
            pick("Underline", "On")
            pick("Shadow", "Off")
            assertEquals(
                listOf(Action.AnnouncementFont("Arial", 24, bold = true, italic = false, underline = true, shadow = false)),
                save(seen),
            )
            type("Font (blank keeps)", "")
            type("Size (blank keeps)", "0")
            pick("Bold", "As set in the tab")
            assertEquals(
                listOf(Action.AnnouncementFont(italic = false, underline = true, shadow = false)),
                save(seen),
            )
        }

    @Test
    fun `the add menu offers dev-only steps only in dev mode`() {
        editor(emptyList()) {
            onNodeWithTag(ROW_ACTIONS_ADD_TAG).performClick()
            waitForIdle()
            onNodeWithTag(addActionKindTag(ActionKind.WAIT)).assertExists()
            ActionKind.entries.filter { it.devOnly }.forEach {
                onNodeWithTag(addActionKindTag(it)).assertDoesNotExist()
            }
        }
        editor(emptyList(), devMode = true) { seen ->
            onNodeWithTag(ROW_ACTIONS_ADD_TAG).performClick()
            waitForIdle()
            onNodeWithTag(addActionKindTag(ActionKind.TAKE)).performClick()
            waitForIdle()
            assertEquals(listOf(Action.Take()), save(seen))
        }
    }
}
