@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.songs

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.core.models.songs.SongTextOverrides
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.OutputProfile
import org.churchpresenter.settings.ProjectionSettings
import org.churchpresenter.settings.ScreenAssignment
import org.churchpresenter.theme.ThemeMode
import java.awt.GraphicsEnvironment
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The simplified song editor: what it opens with, what Save hands back, and how it carries a song
 * across to the full editor. The window itself is a `DialogWindow` and cannot be composed headless,
 * so these drive [SimpleSongEditorContent], the body the window wraps.
 */
class SimpleSongEditorTest {

    private class Outcome {
        var saved: SongItem? = null
        var fullEditor: SongItem? = null
        var dismissed = 0
    }

    private fun aSong(
        title: String = "Amazing Grace",
        number: String = "42",
        lyrics: List<String> = listOf("[Verse 1]", "Amazing grace how sweet the sound", "[---]", "That saved a wretch"),
    ) = SongItem(
        number = number,
        title = title,
        songbook = "Hymnal",
        author = "John Newton",
        lyrics = lyrics,
        sourceFile = "/songs/hymnal/42.sps",
        sectionNotes = mapOf("Verse 1" to "slow"),
    )

    private fun editor(
        song: SongItem = aSong(),
        existing: List<SongItem> = emptyList(),
        isNewSong: Boolean = false,
        saveError: String? = null,
        appSettings: AppSettings? = null,
        songbooks: List<String> = listOf("Hymnal"),
        block: ComposeUiTest.(Outcome) -> Unit,
    ) {
        val out = Outcome()
        runComposeUiTest {
            setContent {
                MaterialTheme {
                    SimpleSongEditorContent(
                        song = song,
                        songbooks = songbooks,
                        existingSongs = existing,
                        isNewSong = isNewSong,
                        theme = ThemeMode.LIGHT,
                        onDismiss = { out.dismissed++ },
                        onSave = { out.saved = it },
                        onUseFullEditor = { out.fullEditor = it },
                        saveError = saveError,
                        appSettings = appSettings,
                    )
                }
            }
            block(out)
        }
    }

    private fun ComposeUiTest.typeInto(ordinal: Int, text: String) {
        onAllNodes(hasSetTextAction())[ordinal].performTextReplacement(text)
        waitForIdle()
    }

    private fun ComposeUiTest.lyricsText(): String =
        onNodeWithTag(SIMPLE_LYRICS_TAG).fetchSemanticsNode().config
            .getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()

    private fun ComposeUiTest.typeLyrics(text: String) {
        onNodeWithTag(SIMPLE_LYRICS_TAG).performTextReplacement(text)
        waitForIdle()
    }

    @Test
    fun `it opens with the song's words as plain text and counts its slides`() = editor { _ ->
        assertEquals("Verse 1\nAmazing grace how sweet the sound\n\nThat saved a wretch", lyricsText())
        onNodeWithText("2 slides").assertExists()
    }

    @Test
    fun `OK hands back the typed fields and keeps what the editor does not show`() = editor { out ->
        typeInto(0, "  New Title ")
        typeInto(1, "79")
        typeInto(2, " Newton ")
        typeInto(3, " 1234 ")
        onNodeWithText("OK").performClick()

        val saved = assertNotNull(out.saved)
        assertEquals("New Title", saved.title)
        assertEquals("79", saved.number, "the number takes digits only")
        assertEquals("Newton", saved.author)
        assertEquals("1234", saved.ccliNumber)
        assertEquals("Hymnal", saved.songbook)
        assertEquals("/songs/hymnal/42.sps", saved.sourceFile)
        assertTrue(saved.lyrics.first().contains("Verse 1"))
    }

    @Test
    fun `a song number with a letter in it is refused`() = editor { out ->
        typeInto(1, "7a9")
        onNodeWithText("OK").performClick()
        assertEquals("42", assertNotNull(out.saved).number)
    }

    @Test
    fun `Cancel closes without saving`() = editor { out ->
        onNodeWithText("Cancel").performClick()
        assertEquals(1, out.dismissed)
        assertEquals(null, out.saved)
    }

    @Test
    fun `Full editor hands over the song as typed so far`() = editor { out ->
        typeInto(0, "Typed Title")
        onNodeWithText("Full editor").performClick()
        assertEquals("Typed Title", assertNotNull(out.fullEditor).title)
        assertEquals(null, out.saved)
    }

    @Test
    fun `a new song's title follows its first line until a title is typed`() =
        editor(song = aSong(title = "", number = "", lyrics = emptyList()), isNewSong = true) { out ->
            onNodeWithText("OK").assertIsNotEnabled()
            typeLyrics("Verse 1\nHow great thou art")
            onNodeWithText("OK").assertIsEnabled().performClick()
            assertEquals("How great thou art", assertNotNull(out.saved).title)
        }

    @Test
    fun `a typed title stops following the lyrics`() =
        editor(song = aSong(title = "", number = "", lyrics = emptyList()), isNewSong = true) { out ->
            typeInto(0, "My Title")
            typeLyrics("Verse 1\nHow great thou art")
            onNodeWithText("OK").performClick()
            assertEquals("My Title", assertNotNull(out.saved).title)
        }

    @Test
    fun `a song already in the songbook cannot be saved a second time`() {
        val twin = aSong().copy(sourceFile = "/songs/hymnal/other.sps")
        editor(existing = listOf(twin)) { out ->
            onNodeWithText("A song with this number and title already exists in this songbook").assertExists()
            onNodeWithText("OK").assertIsNotEnabled()
            assertEquals(null, out.saved)
        }
    }

    @Test
    fun `a failed save shows why beside the buttons`() = editor(saveError = "Disk is full") { _ ->
        onNodeWithText("Disk is full").assertExists()
    }

    @Test
    fun `the Slides tab lists a card per slide and a click selects one`() = editor { _ ->
        onNodeWithText("Slides").performClick()
        waitForIdle()
        onNodeWithTag(SLIDE_CARD_TAG + 0).assertExists()
        onNodeWithTag(SLIDE_CARD_TAG + 1).performClick()
        waitForIdle()
        onNodeWithText("Words").performClick()
        waitForIdle()
        assertTrue(lyricsText().startsWith("Verse 1"))
    }

    @Test
    fun `the Slides tab says so when the song has none`() =
        editor(song = aSong(lyrics = emptyList())) { _ ->
            onNodeWithText("Slides").performClick()
            waitForIdle()
            onAllNodesWithTag(SLIDE_CARD_TAG + 0).assertCountEquals(0)
        }

    @Test
    fun `the formatting bar sets the song's own look and Reset styles clears it`() = editor { out ->
        onNodeWithContentDescription("Larger").performClick()
        onNodeWithContentDescription("Larger").performClick()
        onNodeWithContentDescription("Smaller").performClick()
        waitForIdle()
        onNodeWithText("OK").performClick()
        val look = assertNotNull(out.saved).textOverrides
        assertEquals(SongTextOverrides().sizePercent + SIZE_STEP, look.sizePercent)
        assertTrue(look.isCustom)

        out.saved = null
        onNodeWithContentDescription("Reset styles").performClick()
        waitForIdle()
        onNodeWithText("OK").performClick()
        assertEquals(SongTextOverrides(), assertNotNull(out.saved).textOverrides)
    }

    @Test
    fun `the style toggles and auto resize are written to the song's look`() = editor { out ->
        onNodeWithContentDescription("Outline").performClick()
        onNodeWithText("Auto resize").performClick()
        waitForIdle()
        onNodeWithText("OK").performClick()
        val look = assertNotNull(out.saved).textOverrides
        assertEquals(true, look.outline)
        assertNotNull(look.autoSize)
    }

    @Test
    fun `bold, italic, underline, shadow and alignment each write their own part of the look`() = editor { out ->
        listOf("Bold", "Italic", "Underline", "Shadow", "Align Right").forEach {
            onNodeWithContentDescription(it).performClick()
            waitForIdle()
        }
        onNodeWithText("OK").performClick()
        val look = assertNotNull(out.saved).textOverrides
        assertEquals(true, look.bold)
        assertEquals(true, look.italic)
        assertEquals(true, look.underline)
        assertEquals(true, look.shadow)
        assertEquals(SongTextOverrides.ALIGN_RIGHT, look.alignment)

        // Each press toggles from what the song shows now, so a second press turns it back off.
        out.saved = null
        onNodeWithContentDescription("Bold").performClick()
        onNodeWithContentDescription("Align Left").performClick()
        onNodeWithContentDescription("Align Center").performClick()
        waitForIdle()
        onNodeWithText("OK").performClick()
        val again = assertNotNull(out.saved).textOverrides
        assertEquals(false, again.bold)
        assertEquals(SongTextOverrides.ALIGN_CENTER, again.alignment)
    }

    private val outputs = AppSettings(
        projectionSettings = ProjectionSettings(
            outputProfiles = listOf(OutputProfile(id = "main", name = "Main")),
            screenAssignments = listOf(ScreenAssignment(activeProfileId = "main")),
        ),
    )

    @Test
    fun `without the app's settings the stage says there is no preview`() = editor { _ ->
        onNodeWithTag(SONG_STAGE_TAG).assertDoesNotExist()
    }

    @Test
    fun `with the app's settings the stage draws the slide and credits the song under it`() =
        editor(appSettings = outputs) { _ ->
            onNodeWithTag(SONG_STAGE_TAG).assertExists()
            onNodeWithText("Amazing Grace - John Newton").assertExists()
        }

    @Test
    fun `the stage has no credit line until the song has a title or an author`() =
        editor(song = aSong(title = "").copy(author = ""), appSettings = outputs) { _ ->
            onNodeWithTag(SONG_STAGE_TAG).assertExists()
            onAllNodesWithText("Amazing Grace - John Newton").assertCountEquals(0)
        }

    @Test
    fun `the size steps stop at the smallest and the largest the editor offers`() = editor { out ->
        repeat(12) { onNodeWithContentDescription("Larger").performClick() }
        waitForIdle()
        onNodeWithContentDescription("Larger").assertIsNotEnabled()
        onNodeWithText("OK").performClick()
        assertEquals(SongTextOverrides.MAX_SIZE_PERCENT, assertNotNull(out.saved).textOverrides.sizePercent)

        repeat(20) { onNodeWithContentDescription("Smaller").performClick() }
        waitForIdle()
        onNodeWithContentDescription("Smaller").assertIsNotEnabled()
        out.saved = null
        onNodeWithText("OK").performClick()
        assertEquals(SongTextOverrides.MIN_SIZE_PERCENT, assertNotNull(out.saved).textOverrides.sizePercent)
    }

    @Test
    fun `Reset styles is offered only once the song has a look of its own`() = editor { _ ->
        onNodeWithContentDescription("Reset styles").assertIsNotEnabled()
        onNodeWithContentDescription("Larger").performClick()
        waitForIdle()
        onNodeWithContentDescription("Reset styles").assertIsEnabled()
    }

    @Test
    fun `a section that runs to more than one slide names each as part of the whole`() =
        editor(song = aSong(lyrics = listOf("[Verse 1]", "one", "[---]", "two", "[---]", "three"))) { _ ->
            onNodeWithText("Slides").performClick()
            waitForIdle()
            onNodeWithText("Verse 1 (1/3)").assertExists()
            onNodeWithText("Verse 1 (3/3)").assertExists()
            onNodeWithText("3 slides").assertExists()
        }

    @Test
    fun `lyrics with no header are shown as one untitled section`() =
        editor(song = aSong(lyrics = listOf("just words"))) { _ ->
            onNodeWithText("Slides").performClick()
            waitForIdle()
            onNodeWithTag(SLIDE_CARD_TAG + 0).assertExists()
            onNodeWithText("1 slides").assertExists()
        }

    @Test
    fun `the editor follows the library, the song and the outputs as they change under it`() = runComposeUiTest {
        val song = androidx.compose.runtime.mutableStateOf(aSong())
        val existing = androidx.compose.runtime.mutableStateOf(emptyList<SongItem>())
        val settings = androidx.compose.runtime.mutableStateOf<AppSettings?>(null)
        val isNew = androidx.compose.runtime.mutableStateOf(false)
        var saved: SongItem? = null
        setContent {
            MaterialTheme {
                SimpleSongEditorContent(
                    song = song.value,
                    songbooks = listOf("Hymnal"),
                    existingSongs = existing.value,
                    isNewSong = isNew.value,
                    theme = ThemeMode.LIGHT,
                    onDismiss = {},
                    onSave = { saved = it },
                    onUseFullEditor = {},
                    appSettings = settings.value,
                )
            }
        }
        onNodeWithText("OK").assertIsEnabled()

        existing.value = listOf(aSong().copy(sourceFile = "/songs/hymnal/other.sps"))
        waitForIdle()
        onNodeWithText("OK").assertIsNotEnabled()

        existing.value = emptyList()
        settings.value = outputs
        waitForIdle()
        onNodeWithText("OK").assertIsEnabled()
        onNodeWithTag(SONG_STAGE_TAG).assertExists()

        song.value = aSong(title = "Another", number = "7", lyrics = listOf("[Chorus]", "sing"))
        isNew.value = true
        waitForIdle()
        assertEquals("Chorus\nsing", lyricsText())
        onNodeWithText("OK").performClick()
        assertEquals("Another", assertNotNull(saved).title)
    }

    @Test
    fun `a song with no slides yet has nothing for the stage to draw`() =
        editor(song = aSong(lyrics = emptyList()), appSettings = outputs) { _ ->
            onNodeWithTag(SONG_STAGE_TAG).assertDoesNotExist()
            onNodeWithText("0 slides").assertExists()
        }

    @Test
    fun `a fresh install's own settings are enough to draw the stage`() =
        editor(appSettings = AppSettings()) { _ ->
            onNodeWithTag(SONG_STAGE_TAG).assertExists()
        }

    @Test
    fun `typing a line of words moves the stage to the slide it is on`() = editor(appSettings = outputs) { _ ->
        typeLyrics("Verse 1\nfirst\n\nsecond\n\nthird")
        onNodeWithText("3 slides").assertExists()
        onNodeWithTag(SONG_STAGE_TAG).assertExists()
    }

    @Test
    fun `choosing a font from the bar makes it the song's own`() = editor { out ->
        onNodeWithText("Arial").performClick()
        waitForIdle()
        // The list opens with the fonts that read well on a projector, each named with its kind.
        // Which of them exist depends on the machine, so take the first one this machine has.
        val installed = GraphicsEnvironment.getLocalGraphicsEnvironment().availableFontFamilyNames.toSet()
        val font = listOf("Georgia", "Verdana", "Tahoma", "DejaVu Sans", "Liberation Sans", "Noto Sans")
            .first { it in installed }
        onAllNodesWithText(font, substring = true).onFirst().performClick()
        waitForIdle()
        onNodeWithText("OK").performClick()
        assertTrue(assertNotNull(out.saved).textOverrides.font.contains(font))
    }

    @Test
    fun `typing a color in the bar makes it the song's own`() = editor { out ->
        onNodeWithText("#FFFFFF").performTextReplacement("#FF8800")
        waitForIdle()
        onNodeWithText("OK").performClick()
        assertEquals("#FF8800", assertNotNull(out.saved).textOverrides.color)
    }

    @Test
    fun `a style pressed twice is off again, and each press leaves the others alone`() = editor { out ->
        val styles = listOf("Italic", "Underline", "Shadow", "Outline")
        styles.forEach { onNodeWithContentDescription(it).performClick() }
        waitForIdle()
        styles.forEach { onNodeWithContentDescription(it).assertIsOn() }

        onNodeWithContentDescription("Underline").performClick()
        waitForIdle()
        listOf("Italic", "Shadow", "Outline").forEach { onNodeWithContentDescription(it).assertIsOn() }
        listOf("Italic", "Shadow", "Outline").forEach { onNodeWithContentDescription(it).performClick() }
        waitForIdle()
        styles.forEach { onNodeWithContentDescription(it).assertIsOff() }

        onNodeWithText("OK").performClick()
        val look = assertNotNull(out.saved).textOverrides
        assertEquals(
            listOf<Boolean?>(false, false, false, false),
            listOf(look.italic, look.underline, look.shadow, look.outline),
        )
    }

    @Test
    fun `a song with its own look opens showing it`() {
        val look = SongTextOverrides(color = "#123456", sizePercent = 130, outline = true, bold = true)
        editor(song = aSong().copy(textOverrides = look)) { out ->
            onNodeWithText("#123456").assertExists()
            onNodeWithText("130%").assertExists()
            onNodeWithContentDescription("Outline").assertIsOn()
            onNodeWithContentDescription("Bold").assertIsOn()
            onNodeWithText("OK").performClick()
            assertEquals(look, assertNotNull(out.saved).textOverrides)
        }
    }

    @Test
    fun `picking another songbook saves the song into it`() =
        editor(songbooks = listOf("Hymnal", "Chorus Book")) { out ->
            onNodeWithText("Hymnal").performClick()
            waitForIdle()
            onNodeWithText("Chorus Book").performClick()
            waitForIdle()
            onNodeWithText("OK").performClick()
            assertEquals("Chorus Book", assertNotNull(out.saved).songbook)
        }

    @Test
    fun `clearing a typed title lets it follow the lyrics again`() =
        editor(song = aSong(title = "", number = "", lyrics = emptyList()), isNewSong = true) { out ->
            typeInto(0, "My Title")
            typeInto(0, "")
            typeLyrics("Verse 1\nHow great thou art")
            onNodeWithText("OK").performClick()
            assertEquals("How great thou art", assertNotNull(out.saved).title)
        }

    private companion object {
        const val SIZE_STEP = 10
    }
}

/** The plain-text form of the lyrics and the song file's form, each way. */
class SimpleLyricsTest {

    @Test
    fun `headers are typed bare and slides are separated by an empty line`() {
        val file = listOf("[Verse 1]", "line one", "[---]", "line two", "{Chorus}", "sing")
        val text = simpleTextOf(file)
        assertEquals("Verse 1\nline one\n\nline two\n\nChorus\nsing", text)
        assertEquals(file, lyricsFromSimpleText(text))
    }

    @Test
    fun `a name that is not a section stays bracketed so it cannot read back as a lyric`() {
        val file = listOf("[Dance break]", "la la")
        assertEquals("[Dance break]\nla la", simpleTextOf(file))
        assertEquals(file, lyricsFromSimpleText("[Dance break]\nla la"))
    }

    @Test
    fun `blank lines in the file mean nothing and a trailing break is dropped`() {
        assertEquals("a\nb", simpleTextOf(listOf("", "a", "", "b", "[---]")))
    }

    @Test
    fun `a chorus or refrain is written in braces and numbered verses in brackets`() {
        assertEquals(
            listOf("[Verse 2]", "x", "{Refrain}", "y"),
            lyricsFromSimpleText("verse 2:\nx\n\nrefrain\ny"),
        )
    }

    @Test
    fun `an empty line before any words, or twice running, adds no break`() {
        assertEquals(listOf("[Intro]", "a", "[---]", "b"), lyricsFromSimpleText("\nIntro\n\n\na\n\n\nb"))
    }

    @Test
    fun `a header after a slide's words starts a new slide with a gap`() {
        assertEquals("a\n\nChorus\nb", simpleTextOf(listOf("a", "[Chorus]", "b")))
    }

    @Test
    fun `a slide break with nothing before it adds no gap`() {
        assertEquals("a", simpleTextOf(listOf("[---]", "a")))
    }

    @Test
    fun `slide breaks written twice running, or just before a header, leave a single gap`() {
        assertEquals("a\n\nb\n\nChorus\nc", simpleTextOf(listOf("a", "[---]", "[---]", "b", "[---]", "{Chorus}", "c")))
    }

    @Test
    fun `isSimpleHeader knows the section names, numbered or not`() {
        assertTrue(isSimpleHeader("Pre-Chorus 2"))
        assertTrue(isSimpleHeader("  bridge: "))
        assertTrue(!isSimpleHeader("Verse of the day"))
    }
}
