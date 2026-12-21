@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.schedule

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.showcontrol.Action
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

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
            CompositionLocalProvider(LocalShowControlDevMode provides devMode, LocalTwentyFourHourClock provides true) {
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

    private fun ComposeUiTest.flip(field: String) {
        onNodeWithTag(rowActionFieldTag(field)).performMouseInput { click(center) }
        waitForIdle()
    }

    /** Types [keys] into the time spinner labelled [field], on the 24-hour clock the editor is pinned to. */
    private fun ComposeUiTest.setTime(field: String, keys: List<Key>) {
        val node = onNodeWithText(field.uppercase())
        node.requestFocus()
        waitForIdle()
        keys.forEach { key -> node.performKeyInput { pressKey(key) } }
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
            pick("Bible 1", "NKJV")
            assertEquals(listOf(Action.BibleOrder(listOf("nkjv.spb", "rst.spb"))), save(seen))
            pick("Bible 1", "RST")
            assertEquals(listOf(Action.BibleOrder(listOf("rst.spb"))), save(seen), "a pick already set moves here")
            pick("Bible 1", "None")
            assertEquals(listOf(Action.BibleOrder(emptyList())), save(seen))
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
            Action.SearchBible(),
            Action.ShowPassage(),
            Action.ShowSong(),
            Action.WaitUntil(),
            Action.WaitForOperator(),
            Action.Repeat(),
        ),
    ) { seen ->
        type("Search", "grace")
        type("Passage", "John 3:16")
        type("Song number or title", "12")
        setTime("Time", listOf(Key.One, Key.Zero, Key.Three, Key.Zero))
        type("Note to operator", "Ready?")
        type("Times (0 = until stopped)", "x")
        type("Times (0 = until stopped)", "4")
        assertEquals(
            listOf(
                Action.SearchBible("grace"),
                Action.ShowPassage("John 3:16"),
                Action.ShowSong("12"),
                Action.WaitUntil("10:30"),
                Action.WaitForOperator("Ready?"),
                Action.Repeat(4),
            ),
            save(seen),
        )
    }

    @Test
    fun `a song search is typed, a tab picked, and a macro not on offer typed`() =
        editor(listOf(Action.SearchSongs(), Action.SelectTab("BIBLE"), Action.RunMacro(""))) { seen ->
            type("Search", "love")
            pick("Tab", "Songs")
            type("Macro name", "Walk in")
            assertEquals(
                listOf(Action.SearchSongs("love"), Action.SelectTab("SONGS"), Action.RunMacro("Walk in")),
                save(seen),
            )
        }

    @Test
    fun `picture steps take a folder, a picture counted from one, and a slideshow's playback`() = editor(
        listOf(Action.OpenPictures("/pics/Easter"), Action.ShowPicture(), Action.PlaySlideshow()),
    ) { seen ->
        onNodeWithText("Browse...").assertExists()
        onNodeWithText("/pics/Easter").assertExists()
        type("Picture", "3")
        pick("Loop", "On")
        type("Seconds a picture", "5")
        type("Transition (ms)", "500")
        pick("Animation", "Slide Left")
        assertEquals(
            listOf(
                Action.OpenPictures("/pics/Easter"),
                Action.ShowPicture(2),
                Action.PlaySlideshow(loop = true, interval = 5.0, transitionMs = 500, animation = "SLIDE_LEFT"),
            ),
            save(seen),
        )
        type("Seconds a picture", "x")
        assertEquals(null, (save(seen)[2] as Action.PlaySlideshow).interval)
        type("Seconds a picture", "0")
        type("Transition (ms)", "")
        pick("Animation", "As set in the tab")
        pick("Loop", "As set in the tab")
        assertEquals(Action.PlaySlideshow(), save(seen)[2])
    }

    @Test
    fun `a slideshow shown from a folder keeps its folder, chosen only with Browse`() =
        editor(listOf(Action.ShowPictures("/pics"))) { seen ->
            onNodeWithText("/pics").assertExists()
            onNodeWithText("Browse...").assertExists()
            assertEquals(listOf(Action.ShowPictures("/pics")), save(seen))
        }

    @Test
    fun `presentation steps take a deck, a slide, playback, blank and loop`() = editor(
        listOf(
            Action.OpenPresentation("/decks/talk.pptx"),
            Action.GoToSlide(),
            Action.PlayPresentation(),
            Action.PresentationBlank(on = false),
        ),
    ) { seen ->
        onNodeWithText("/decks/talk.pptx").assertExists()
        type("Slide", "7")
        type("Seconds a slide", "2.5")
        flip("Blank")
        pick("Loop", "Off")
        assertEquals(Action.PlayPresentation(loop = false, interval = 2.5), save(seen)[2])
        pick("Loop", "As set in the tab")
        assertEquals(
            listOf(
                Action.OpenPresentation("/decks/talk.pptx"),
                Action.GoToSlide(6),
                Action.PlayPresentation(interval = 2.5),
                Action.PresentationBlank(on = true),
            ),
            save(seen),
        )
    }

    @Test
    fun `a deck shown live keeps its file, and a deck loop is switched on and off`() =
        editor(listOf(Action.ShowPresentation("/decks/a.pdf"), Action.PresentationLoop(on = false))) { seen ->
            onNodeWithText("/decks/a.pdf").assertExists()
            flip("Loop")
            assertEquals(
                listOf(Action.ShowPresentation("/decks/a.pdf"), Action.PresentationLoop(on = true)),
                save(seen),
            )
            flip("Loop")
            assertEquals(Action.PresentationLoop(on = false), save(seen)[1])
        }

    @Test
    fun `media steps take a file, a time, a volume, switches and a scale`() = editor(
        listOf(
            Action.OpenMedia("/media/intro.mp4"),
            Action.MediaSeek(),
            Action.MediaVolume(),
            Action.MediaMute(on = false),
            Action.MediaSubtitles(on = true),
        ),
    ) { seen ->
        onNodeWithText("/media/intro.mp4").assertExists()
        type("Time (1:30 or seconds)", "1:")
        assertEquals(Action.MediaSeek(), save(seen)[1], "half a time is not a time")
        type("Time (1:30 or seconds)", "1:30")
        type("Volume (0–100)", "abc")
        type("Volume (0–100)", "150")
        flip("Mute")
        flip("Subtitles")
        assertEquals(
            listOf(
                Action.OpenMedia("/media/intro.mp4"),
                Action.MediaSeek(90.0),
                Action.MediaVolume(100),
                Action.MediaMute(on = true),
                Action.MediaSubtitles(on = false),
            ),
            save(seen),
        )
    }

    @Test
    fun `a media loop is switched and a scale picked`() =
        editor(listOf(Action.MediaLoop(on = false), Action.MediaScale())) { seen ->
            flip("Loop")
            pick("Scale", "Stretch")
            assertEquals(listOf(Action.MediaLoop(on = true), Action.MediaScale("STRETCH")), save(seen))
        }

    @Test
    fun `a skip goes either way, and a shown file is kept`() =
        editor(listOf(Action.MediaSeek(10.0, relative = true), Action.ShowMedia("/media/song.mp3"))) { seen ->
            type("Seconds (negative goes back)", "-")
            type("Seconds (negative goes back)", "-5")
            onNodeWithText("/media/song.mp3").assertExists()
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
            Action.ShowAnnouncement(),
            Action.AnnouncementTextColor(),
            Action.AnnouncementPosition(),
            Action.AnnouncementAlignment(),
            Action.AnnouncementAnimation(),
            Action.AnnouncementLoops(),
            Action.AnnouncementShowFor(),
            Action.AnnouncementSpeed(),
        ),
    ) { seen ->
        type("Text (blank keeps the tab's)", "Welcome")
        onNodeWithContentDescription("Top Left").performMouseInput { click(center) }
        waitForIdle()
        onNodeWithContentDescription("Align Right").performClick()
        waitForIdle()
        onNodeWithContentDescription("Align Justify").assertDoesNotExist()
        pick("Animation", "Fade")
        type("Loops (0 = until cleared)", "x")
        type("Loops (0 = until cleared)", "150")
        type("Seconds (0 = until cleared)", "x")
        type("Seconds (0 = until cleared)", "30")
        type("Seconds a pass", "0")
        type("Seconds a pass", "8.5")
        assertEquals(
            listOf(
                Action.ShowAnnouncement("Welcome"),
                Action.AnnouncementTextColor(),
                Action.AnnouncementPosition("Top Left"),
                Action.AnnouncementAlignment("Right"),
                Action.AnnouncementAnimation("FADE"),
                Action.AnnouncementLoops(99),
                Action.AnnouncementShowFor(30),
                Action.AnnouncementSpeed(8.5),
            ),
            save(seen),
        )
    }

    @Test
    fun `a text color is typed as hex, and its swatch opens the picker`() =
        editor(listOf(Action.AnnouncementTextColor("#123456"))) { seen ->
            type("Color", "#ff8800")
            assertEquals(listOf(Action.AnnouncementTextColor("#FF8800")), save(seen))
            val inputs = onAllNodes(hasSetTextAction()).fetchSemanticsNodes().size
            onAllNodes(hasContentDescription("Choose Color"))[0].performMouseInput { click(center) }
            waitForIdle()
            val opened = onAllNodes(hasSetTextAction()).fetchSemanticsNodes().size
            assertTrue(opened > inputs, "the picker opens with its hex")
        }

    @Test
    fun `a background cleared goes transparent, and a color typed brings it back`() =
        editor(listOf(Action.AnnouncementBackground("#112233"))) { seen ->
            type("Color", "")
            assertEquals(listOf(Action.AnnouncementBackground("#00000000")), save(seen))
            type("Color", "#445566")
            assertEquals(listOf(Action.AnnouncementBackground("#445566")), save(seen))
        }

    @Test
    fun `an announcement font keeps its face, sets a size, and turns each style on or back to the tab's`() =
        editor(listOf(Action.AnnouncementFont("Arial"))) { seen ->
            onNodeWithTag(rowActionFieldTag("Font (blank keeps)")).assertExists()
            type("Size (blank keeps)", "24")
            listOf("Bold", "Italic", "Underline").forEach { style ->
                onNodeWithContentDescription(style).performClick()
                waitForIdle()
            }
            onNodeWithContentDescription("Strikethrough").assertDoesNotExist()
            flip("Shadow")
            assertEquals(
                listOf(
                    Action.AnnouncementFont("Arial", 24, bold = true, italic = true, underline = true, shadow = true),
                ),
                save(seen),
            )
            type("Size (blank keeps)", "x")
            val size = (save(seen).single() as Action.AnnouncementFont).size
            assertEquals(null, size, "a size that is no number keeps the tab's")
            type("Size (blank keeps)", "0")
            onNodeWithContentDescription("Bold").performClick()
            waitForIdle()
            flip("Shadow")
            assertEquals(
                listOf(Action.AnnouncementFont("Arial", italic = true, underline = true)),
                save(seen),
            )
        }

    @Test
    fun `italic and underline switched back off keep the tab's`() =
        editor(listOf(Action.AnnouncementFont(italic = true, underline = true))) { seen ->
            onNodeWithContentDescription("Italic").performClick()
            onNodeWithContentDescription("Underline").performClick()
            waitForIdle()
            assertEquals(listOf(Action.AnnouncementFont()), save(seen))
        }

    @Test
    fun `an alignment the buttons do not offer leaves none picked until one is`() =
        editor(listOf(Action.AnnouncementAlignment("Justify"))) { seen ->
            onNodeWithContentDescription("Align Left").performClick()
            waitForIdle()
            assertEquals(listOf(Action.AnnouncementAlignment("Left")), save(seen))
        }

    @Test
    fun `a media volume within range is taken as typed`() = editor(listOf(Action.MediaVolume(10))) { seen ->
        type("Volume (0–100)", "40")
        assertEquals(listOf(Action.MediaVolume(40)), save(seen))
    }

    @Test
    fun `the draft starts over when the row's actions change`() = runComposeUiTest {
        var actions by mutableStateOf(listOf<Action>(Action.SearchBible("grace")))
        var saved: List<Action>? = null
        setContent {
            MaterialTheme {
                Box(Modifier.size(900.dp, 900.dp)) {
                    RowActionsDialogContent(song, actions, listOf(song), choices, { saved = it }, {})
                }
            }
        }
        onNodeWithText("grace").assertExists()
        actions = listOf(Action.SearchBible("mercy"))
        waitForIdle()
        onNodeWithText("mercy").assertExists()
        onNodeWithTag(ROW_ACTIONS_SAVE_TAG).performClick()
        waitForIdle()
        assertEquals(listOf(Action.SearchBible("mercy")), saved)
    }

    @Composable
    private fun Host(action: Action, tick: Int, onChange: (Action) -> Unit) {
        Text("tick $tick")
        // A new callback each tick: the fields redraw with the same step and a new way to report it.
        val report: (Action) -> Unit = { onChange(if (tick < 0) Action.NextItem else it) }
        SlideFields(action, report)
        MediaFields(action, report)
        AnnouncementFields(action, report)
        RowActionFields(action, choices, listOf(song), report)
    }

    @Test
    fun `a step's fields follow its action as it changes, and redraw unchanged`() = runComposeUiTest {
        val steps = listOf(
            "Folder" to listOf(Action.OpenPictures("/a"), Action.OpenPictures("/b")),
            "Folder" to listOf(Action.ShowPictures("/a"), Action.ShowPictures("/b")),
            "Presentation" to listOf(Action.OpenPresentation("/a"), Action.OpenPresentation("/b")),
            "Presentation" to listOf(Action.ShowPresentation("/a"), Action.ShowPresentation("/b")),
            "Picture" to listOf(Action.ShowPicture(1), Action.ShowPicture(2)),
            "Slide" to listOf(Action.GoToSlide(1), Action.GoToSlide(2)),
            "Seconds a picture" to listOf(Action.PlaySlideshow(interval = 1.0), Action.PlaySlideshow(interval = 2.0)),
            "Seconds a slide" to
                listOf(Action.PlayPresentation(interval = 1.0), Action.PlayPresentation(interval = 2.0)),
            "Blank" to listOf(Action.PresentationBlank(true), Action.PresentationBlank(false)),
            "Loop" to listOf(Action.PresentationLoop(true), Action.PresentationLoop(false)),
            "Media file" to listOf(Action.OpenMedia("/a"), Action.OpenMedia("/b")),
            "Media file" to listOf(Action.ShowMedia("/a"), Action.ShowMedia("/b")),
            "Time (1:30 or seconds)" to listOf(Action.MediaSeek(1.0), Action.MediaSeek(2.0)),
            "Seconds (negative goes back)" to listOf(Action.MediaSeek(1.0, true), Action.MediaSeek(2.0, true)),
            "Volume (0–100)" to listOf(Action.MediaVolume(10), Action.MediaVolume(20)),
            "Mute" to listOf(Action.MediaMute(true), Action.MediaMute(false)),
            "Subtitles" to listOf(Action.MediaSubtitles(true), Action.MediaSubtitles(false)),
            "Loop" to listOf(Action.MediaLoop(true), Action.MediaLoop(false)),
            "Scale" to listOf(Action.MediaScale("FIT"), Action.MediaScale("FILL")),
            "Text (blank keeps the tab's)" to listOf(Action.ShowAnnouncement("a"), Action.ShowAnnouncement("b")),
            "Color" to listOf(Action.AnnouncementTextColor("#111111"), Action.AnnouncementTextColor("#222222")),
            "Color" to listOf(Action.AnnouncementBackground("#111111"), Action.AnnouncementBackground("#222222")),
            "Position" to listOf(Action.AnnouncementPosition("Center"), Action.AnnouncementPosition("Top Left")),
            "Animation" to listOf(Action.AnnouncementAnimation("FADE"), Action.AnnouncementAnimation("NONE")),
            "Loops (0 = until cleared)" to listOf(Action.AnnouncementLoops(1), Action.AnnouncementLoops(2)),
            "Seconds (0 = until cleared)" to listOf(Action.AnnouncementShowFor(1), Action.AnnouncementShowFor(2)),
            "Seconds a pass" to listOf(Action.AnnouncementSpeed(1.0), Action.AnnouncementSpeed(2.0)),
            "Font (blank keeps)" to listOf(Action.AnnouncementFont("A"), Action.AnnouncementFont("B")),
            "Bible 1" to listOf(Action.BibleOrder(listOf("kjv.spb")), Action.BibleOrder(listOf("rst.spb"))),
            "Language 1" to listOf(Action.SongLanguageOrder(listOf(0)), Action.SongLanguageOrder(listOf(1))),
            "Songbook" to listOf(Action.FilterSongbook("Hymns"), Action.FilterSongbook("Psalms")),
        )
        var action by mutableStateOf<Action>(Action.NextItem)
        var tick by mutableStateOf(0)
        var changed: Action? = null
        setContent { MaterialTheme { Host(action, tick) { changed = it } } }
        steps.forEach { (label, pair) ->
            pair.forEach { step ->
                action = step
                waitForIdle()
                tick++
                waitForIdle()
                assertTrue(onAllNodesWithTag(rowActionFieldTag(label)).fetchSemanticsNodes().isNotEmpty(), label)
            }
        }
        assertEquals(null, changed, "drawing a step changes nothing")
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
            onNodeWithText("Close").performClick()
            waitForIdle()
            onNodeWithTag(addActionKindTag(ActionKind.WAIT)).assertDoesNotExist()
        }
        editor(emptyList(), devMode = true) {
            onNodeWithTag(ROW_ACTIONS_ADD_TAG).performClick()
            waitForIdle()
            ActionKind.entries.filter { it.devOnly }.forEach {
                onNodeWithTag(addActionKindTag(it)).assertExists()
            }
        }
    }
}
