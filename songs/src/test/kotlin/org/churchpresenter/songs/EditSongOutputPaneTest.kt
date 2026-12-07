@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.songs

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextRange
import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.core.models.songs.SongTextOverrides
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.OutputProfile
import org.churchpresenter.settings.ProjectionSettings
import org.churchpresenter.settings.ScreenAssignment
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.theme.ThemeMode
import androidx.compose.ui.test.performTextReplacement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The song editor's Output tab: the slide under the cursor on both kinds of output, a verse or a
 * line at a time, the song's own look, and the Voice 2 button — read back from what Save hands over.
 */
class EditSongOutputPaneTest {

    private object Label {
        const val SAVE = "Save"
        const val VERSE = "1 Verse"
        const val LINE = "1 Line"
        const val LARGER = "Larger"
        const val SMALLER = "Smaller"
        const val VOICE_2 = "Voice 2"
        const val VOICE_3 = "Voice 3"
        const val COLOR = "Color…"
        const val OK = "OK"
        const val LOOK = "This song's look"
    }

    /** The lyrics box among the editor's typed fields; `EditSongContentTest` pins the order. */
    private val LYRICS_FIELD = 8

    private val lyrics = listOf("[Verse 1]", "Amazing grace", "2>That saved", "I once was lost")

    private fun song(look: SongTextOverrides = SongTextOverrides()) = SongItem(
        number = "1",
        title = "Grace",
        songbook = "Book",
        lyrics = lyrics,
        sourceFile = "/songs/book/1.song",
        textOverrides = look,
    )

    private val outputs = AppSettings(
        projectionSettings = ProjectionSettings(
            outputProfiles = listOf(
                OutputProfile(id = "main", name = "Main"),
                OutputProfile(
                    id = "band",
                    name = "Stream",
                    displayMode = Constants.DISPLAY_MODE_LOWER_THIRD_HORIZONTAL,
                ),
            ),
            screenAssignments = listOf(ScreenAssignment(activeProfileId = "main")),
        ),
    )

    private fun editor(
        song: SongItem = song(),
        appSettings: AppSettings? = outputs,
        block: ComposeUiTest.(() -> SongItem?) -> Unit,
    ) {
        var saved: SongItem? = null
        runComposeUiTest {
            setContent {
                MaterialTheme {
                    EditSongContent(
                        backgroundButton = testBackgroundButton,
                        song = song,
                        songbooks = listOf("Book"),
                        existingSongs = emptyList(),
                        isNewSong = false,
                        theme = ThemeMode.LIGHT,
                        appSettings = appSettings,
                        onDismiss = {},
                        onSave = { s, _ -> saved = s },
                    )
                }
            }
            block { saved }
        }
    }

    private fun ComposeUiTest.tap(text: String) {
        onNodeWithText(text).performClick()
        waitForIdle()
    }

    /** The look card sits below the previews, so each control is scrolled to before it is pressed. */
    private fun ComposeUiTest.press(description: String) {
        onNodeWithContentDescription(description).performScrollTo().performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.reset(key: String) {
        onNodeWithTag(SONG_LOOK_RESET_TAG + key).performScrollTo().performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.tab(tag: String) {
        onNodeWithTag(tag).performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.caretAt(offset: Int) {
        onAllNodes(hasSetTextAction())[LYRICS_FIELD].performTextInputSelection(TextRange(offset))
        waitForIdle()
    }

    private fun ComposeUiTest.onFullPreview(text: String) =
        onAllNodes(hasText(text, substring = true) and hasAnyAncestor(hasTestTag(OUTPUT_PREVIEW_FULL_TAG)))

    private val body = lyrics.joinToString("\n")

    // ── The tabs ────────────────────────────────────────────────────────────────

    @Test
    fun `the editor opens on the output and Chords swaps it for the chord pane`() = editor {
        onNodeWithTag(OUTPUT_PREVIEW_FULL_TAG).assertExists()
        onNodeWithTag(OUTPUT_PREVIEW_BAND_TAG).assertExists()
        onNodeWithText(Label.LOOK).assertExists()

        tab(RIGHT_PANE_CHORDS_TAG)
        onNodeWithTag(OUTPUT_PREVIEW_FULL_TAG).assertDoesNotExist()

        tab(RIGHT_PANE_OUTPUT_TAG)
        onNodeWithTag(OUTPUT_PREVIEW_FULL_TAG).assertExists()
    }

    @Test
    fun `without the app's settings there is only the chord pane`() = editor(appSettings = null) {
        onNodeWithTag(RIGHT_PANE_OUTPUT_TAG).assertDoesNotExist()
        onNodeWithTag(OUTPUT_PREVIEW_FULL_TAG).assertDoesNotExist()
    }

    @Test
    fun `with no lyrics the output says what it will show`() = editor(song = song().copy(lyrics = emptyList())) {
        onNodeWithTag(OUTPUT_PREVIEW_FULL_TAG).assertDoesNotExist()
        onNodeWithText("Type some lyrics", substring = true).assertExists()
        onNodeWithText(Label.LOOK).assertExists("the look can be set before there are words")
    }

    // ── A verse or a line at a time ─────────────────────────────────────────────

    @Test
    fun `1 Verse shows the whole slide and 1 Line the line under the cursor with its answer`() = editor {
        caretAt(body.indexOf("grace"))
        assertTrue(onFullPreview("I once was lost").fetchSemanticsNodes().isNotEmpty(), "the verse is all there")

        tap(Label.LINE)
        assertTrue(onFullPreview("Amazing grace").fetchSemanticsNodes().isNotEmpty())
        assertTrue(onFullPreview("That saved").fetchSemanticsNodes().isNotEmpty(), "the answer shows with its line")
        assertTrue(onFullPreview("I once was lost").fetchSemanticsNodes().isEmpty(), "the next line waits")

        caretAt(body.indexOf("once"))
        assertTrue(
            onFullPreview("I once was lost").fetchSemanticsNodes().isNotEmpty(),
            "the preview follows the cursor",
        )
        assertTrue(onFullPreview("Amazing grace").fetchSemanticsNodes().isEmpty())

        tap(Label.VERSE)
        assertTrue(onFullPreview("Amazing grace").fetchSemanticsNodes().isNotEmpty())
    }

    // ── The song's own look ─────────────────────────────────────────────────────

    @Test
    fun `the size steps in tens and its reset hands it back to the profile`() = editor { saved ->
        onNodeWithTag(SONG_LOOK_RESET_TAG + "size").assertDoesNotExist()

        press(Label.LARGER)
        press(Label.LARGER)
        sizeField("120").assertExists()
        press(Label.SMALLER)
        tap(Label.SAVE)
        assertEquals(110, saved()?.textOverrides?.sizePercent)

        reset("size")
        sizeField("100").assertExists()
        tap(Label.SAVE)
        assertEquals(SongTextOverrides(), saved()?.textOverrides)
    }

    @Test
    fun `the size stops at the top of its range`() = editor(song = song(SongTextOverrides(sizePercent = 200))) {
        onNodeWithContentDescription(Label.LARGER).assertIsNotEnabled()
        press(Label.SMALLER)
        sizeField("190").assertExists()
        onNodeWithContentDescription(Label.LARGER).assertIsEnabled()
    }

    @Test
    fun `the size stops at the bottom of its range`() = editor(song = song(SongTextOverrides(sizePercent = 60))) {
        press(Label.SMALLER)
        sizeField("50").assertExists()
        onNodeWithContentDescription(Label.SMALLER).assertIsNotEnabled()
    }

    /** The size field showing [percent]; the kit field shows the bare number. */
    private fun ComposeUiTest.sizeField(percent: String) = onNode(hasSetTextAction() and hasText(percent))

    private val ownLook = SongTextOverrides(
        sizePercent = 90,
        color = "#A8D8FF",
        secondVoiceColor = "#FF8A65",
        thirdVoiceColor = "#4EA72E",
    )

    @Test
    fun `typing a color writes the song's own color and leaves the voices alone`() = editor(
        song = song(ownLook),
    ) { saved ->
        onNode(hasSetTextAction() and hasText("#A8D8FF")).performTextReplacement("#112233")
        waitForIdle()
        tap(Label.SAVE)
        assertEquals("#112233", saved()?.textOverrides?.color)
        assertEquals("#FF8A65", saved()?.textOverrides?.secondVoiceColor)
    }

    @Test
    fun `each of the song's own values has a reset, and each reset drops only its own`() = editor(
        song = song(ownLook.copy(font = "Georgia")),
    ) { saved ->
        reset("font")
        tap(Label.SAVE)
        assertEquals(ownLook, saved()?.textOverrides)

        reset("voice3")
        tap(Label.SAVE)
        assertEquals("", saved()?.textOverrides?.thirdVoiceColor)
        assertEquals("#FF8A65", saved()?.textOverrides?.secondVoiceColor, "the voice-2 colour stays")

        reset("color")
        reset("voice2")
        tap(Label.SAVE)
        assertEquals(SongTextOverrides(sizePercent = 90), saved()?.textOverrides)
        onNodeWithTag(SONG_LOOK_RESET_TAG + "voice2").assertDoesNotExist()
        onNodeWithTag(SONG_LOOK_RESET_TAG + "voice3").assertDoesNotExist()
    }

    // ── The Voice 2 button ──────────────────────────────────────────────────────

    @Test
    fun `Voice 2 marks the cursor's line and pressing it again unmarks it`() = editor { saved ->
        caretAt(body.indexOf("once"))

        tap(Label.VOICE_2)
        tap(Label.SAVE)
        assertEquals(listOf("[Verse 1]", "Amazing grace", "2>That saved", "2>I once was lost"), saved()?.lyrics)

        tap(Label.VOICE_2)
        tap(Label.SAVE)
        assertEquals(lyrics, saved()?.lyrics)
    }

    @Test
    fun `Voice 3 marks the cursor's line in the third voice`() = editor { saved ->
        caretAt(body.indexOf("once"))

        tap(Label.VOICE_3)
        tap(Label.SAVE)
        assertEquals(listOf("[Verse 1]", "Amazing grace", "2>That saved", "3>I once was lost"), saved()?.lyrics)
    }

    @Test
    fun `Color picks a colour for the cursor's line, and again takes it off`() = editor { saved ->
        caretAt(body.indexOf("once"))

        tap(Label.COLOR)
        tap(Label.OK)
        tap(Label.SAVE)
        assertEquals(listOf("[Verse 1]", "Amazing grace", "2>That saved", "#E91E63>I once was lost"), saved()?.lyrics)

        tap(Label.COLOR)
        tap(Label.SAVE)
        assertEquals(lyrics, saved()?.lyrics, "on a coloured line it takes the colour off, with no picker")
    }

    @Test
    fun `the voice markup is in the legend`() = editor {
        onNodeWithText("2>line").assertExists()
        onNodeWithText("2>(words)").assertExists()
        onNodeWithText("3>line").assertExists()
        onNodeWithText("#hex>line").assertExists()
    }
}
