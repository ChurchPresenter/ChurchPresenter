@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.songs.screenshot

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.songs.SongBackground
import org.churchpresenter.core.models.songs.SongBackgroundType
import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.core.models.songs.SongTextOverrides
import org.churchpresenter.core.models.songs.SongTuning
import org.churchpresenter.profiles.SONG_BACKGROUND_BUTTON_TAG
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.OutputProfile
import org.churchpresenter.settings.ProjectionSettings
import org.churchpresenter.settings.ScreenAssignment
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.screenshot.PinnedFonts
import org.churchpresenter.sharedui.screenshot.bothThemes
import org.churchpresenter.sharedui.screenshot.captureTo
import org.churchpresenter.songs.EditSongContent
import org.churchpresenter.songs.RIGHT_PANE_IN_ORDER_TAG
import org.churchpresenter.songs.SONG_LOOK_RESET_TAG
import org.churchpresenter.songs.testBackgroundButton
import org.churchpresenter.theme.ChurchPresenterTheme
import kotlin.test.Test

/**
 * The song editor, in both themes.
 *
 * Shot through `EditSongContent` — the body `EditSongDialog`'s `DialogWindow` wraps, extracted so it
 * can be composed headless — and boxed at the window's own 1120x760, so a reviewer sees the editor
 * at the size it really opens at.
 *
 * The editor's own `theme` parameter is passed to match the palette being captured. It is what the
 * chord preview colours its section labels from, so a light shot rendered with the dark value would
 * put dark-theme inks on a light page.
 */
class EditSongDialogScreenshotTest {

    private fun shoot(
        name: String,
        song: SongItem = amazingGrace(),
        existingSongs: List<SongItem> = emptyList(),
        isNewSong: Boolean = false,
        songbooks: List<String> = listOf("Hymnal", "Chorus Book", "Christmas"),
        tuning: SongTuning = SongTuning(),
        showTuningFields: Boolean = false,
        chordsVisible: Boolean = true,
        /** The install's language names, and the Language name field that edits them; null hides it. */
        languageNames: List<String>? = null,
        rootIndex: Int = 0,
        /** What the outputs draw by: given, the right pane opens on the Output tab, as it does from the Songs tab. */
        appSettings: AppSettings? = null,
        drive: ComposeUiTest.() -> Unit = {},
    ) = bothThemes(SECTION, name) { mode, file ->
        runComposeUiTest {
            setContent {
                PinnedFonts {
                    ChurchPresenterTheme(themeMode = mode) {
                        Box(Modifier.size(1120.dp, 760.dp)) {
                            EditSongContent(
                                backgroundButton = testBackgroundButton,
                                song = song,
                                songbooks = songbooks,
                                existingSongs = existingSongs,
                                isNewSong = isNewSong,
                                theme = mode,
                                tuning = tuning,
                                showTuningFields = showTuningFields,
                                chordsVisible = chordsVisible,
                                onChordsVisibleChange = {},
                                languageNames = languageNames.orEmpty(),
                                appSettings = appSettings,
                                onDismiss = {},
                                onSave = { _, _ -> },
                            )
                        }
                    }
                }
            }
            drive()
            waitForIdle()
            captureTo(file, rootIndex)
        }
    }

    // ── Opening it ──────────────────────────────────────────────────────────────────────────────

    /** The shape most songs in a library really have: a title, a book, a number and the words. */
    @Test
    fun `editing a song with only the essentials filled in`() = shoot("editing", song = sparse())

    @Test
    fun `a brand new song`() = shoot("new_song", song = blankSong(), isNewSong = true)

    /** Every field a song can carry — alias, author, composer, CCLI number, tune. */
    @Test
    fun `a song filled in as completely as it can be`() =
        shoot("fully_filled", song = amazingGrace().copy(alias = "H 42"))

    /** Chords in the lyrics, previewed beside them and coloured by section. */
    @Test
    fun `a song with chords`() = shoot("with_chords", song = withChords())

    /**
     * A chorus broken across two slides by a manual `[---]`: the marker drawn as the divider it is
     * in the lyrics box, and the preview showing two slides that are both still the chorus.
     */
    @Test
    fun `a section split across slides`() = shoot("slide_break", song = splitChorus())

    @Test
    fun `the chord column turned off`() = shoot("chords_hidden", song = withChords(), chordsVisible = false)

    /** Transposed up two: every chord rewritten in the lyrics box, and the chip that takes it back. */
    @Test
    fun `a song transposed`() = shoot("chords_transposed", song = withChords()) {
        repeat(2) {
            onNodeWithContentDescription("Transpose up").performClick()
            waitForIdle()
        }
    }

    /** The chord picker open, a root and a type chosen, ready to insert. */
    @Test
    fun `the chord picker open`() = shoot("chord_picker", song = withChords()) {
        onNodeWithText("BUILD A CHORD").performClick()
        waitForIdle()
        onNodeWithText("F#").performClick()
        onNodeWithText("m7").performClick()
        waitForIdle()
    }

    // ── The second language ─────────────────────────────────────────────────────────────────────

    @Test
    fun `the secondary pane`() = shoot("secondary_pane", song = bilingual()) {
        onNodeWithText(SECONDARY_PANE).performClick()
        waitForIdle()
    }

    @Test
    fun `a bilingual song on its primary pane`() = shoot("bilingual", song = bilingual())

    /** The languages named for the install: the pane tabs and the Language name field carry them. */
    @Test
    fun `a bilingual song with named languages`() =
        shoot("language_names", song = bilingual(), languageNames = listOf("English", "Español"))

    // ── Things that stop a save ─────────────────────────────────────────────────────────────────

    /** Another song already carries this number in this book, so Save is shut and says why. */
    @Test
    fun `a duplicate number`() = shoot(
        "duplicate_number",
        song = amazingGrace().copy(sourceFile = ""),
        isNewSong = true,
        existingSongs = listOf(amazingGrace()),
    )

    // Not shot: an empty editor with Save shut. That is exactly what `new_song` above is — a brand
    // new song opens with nothing in it — and the two render byte for byte the same.

    // ── Tuning, shown only when a stage monitor wants it ────────────────────────────────────────

    @Test
    fun `the capo and tempo fields`() = shoot(
        "tuning_fields",
        song = withChords(),
        tuning = SongTuning(bpm = 72, capo = 2),
        showTuningFields = true,
    )

    // ── The song's own background ───────────────────────────────────────────────────────────────

    /** The chip sits quiet while the song inherits: an empty swatch struck through. */
    @Test
    fun `the background chip while the song inherits`() = shoot("background_inherited")

    /** Tinted, and showing what the song is actually set to. */
    @Test
    fun `the background chip on a song with its own background`() =
        shoot("background_custom", song = amazingGrace().copy(background = DUSK, lowerThirdBackground = BAND))

    /** Its panel, anchored under it. A popup is its own compose root, hence rootIndex 1. */
    @Test
    fun `the background panel open`() = shoot(
        "background_panel",
        song = amazingGrace().copy(background = DUSK, lowerThirdBackground = BAND),
        rootIndex = 1,
    ) {
        onNodeWithTag(SONG_BACKGROUND_BUTTON_TAG).performClick()
        waitForIdle()
    }

    // ── The second voice and the Output tab ─────────────────────────────────────────────────────

    /** `2>` lines, `2>(…)` words and a `[voice: 2]` block, tinted in the lyrics box. */
    @Test
    fun `a song with a second voice`() = shoot("second_voice", song = secondVoice())

    /** A liturgy with `3>` answers beside `2>` ones, each voice tinted in its own ink. */
    @Test
    fun `a song with a third voice`() = shoot("third_voice", song = thirdVoice())

    /** A line at a time on a liturgy: the question with both its voice-2 and voice-3 answers. */
    @Test
    fun `the output of a third voice a line at a time`() =
        shoot("third_voice_output", song = thirdVoice(), appSettings = OUTPUTS) {
            onNodeWithText("1 Line").performClick()
            waitForIdle()
        }

    /** Lines and words in colours of their own, the Color… button beside the voices, the slide in 1 Line. */
    @Test
    fun `a song with colours of its own`() =
        shoot("colored_lines", song = wedding(), appSettings = OUTPUTS) {
            onNodeWithText("1 Line").performClick()
            waitForIdle()
        }

    /** The Output tab a verse at a time: the slide under the cursor on full screen and on the band. */
    @Test
    fun `the output a verse at a time`() = shoot("output_verse", song = secondVoice(), appSettings = OUTPUTS)

    /** A line at a time: the line under the cursor and the voice-2 line answering it, together. */
    @Test
    fun `the output a line at a time`() = shoot("output_line", song = secondVoice(), appSettings = OUTPUTS) {
        onNodeWithText("1 Line").performClick()
        waitForIdle()
    }

    /** A song with its own font, size and colours: the previews draw them, each row offers its reset. */
    @Test
    fun `the output of a song with its own look`() = shoot(
        "output_own_look",
        song = secondVoice().copy(textOverrides = SongTextOverrides("Georgia", 120, "#A8D8FF", "#FF8A65")),
        appSettings = OUTPUTS,
    ) {
        onNodeWithTag(SONG_LOOK_RESET_TAG + "voice2").performScrollTo()
        waitForIdle()
    }

    // ── Order, comments and section cues ────────────────────────────────────────────────────────

    /** A custom order in the Order column, with the song's comments filled in under the editor. */
    @Test
    fun `a custom order with comments`() = shoot("custom_order", song = arranged())

    /** The In order tab: the song as it plays, a cue typed under each section's label. */
    @Test
    fun `the In order tab with section cues`() = shoot("in_order_cues", song = arranged(), appSettings = OUTPUTS) {
        onNodeWithTag(RIGHT_PANE_IN_ORDER_TAG).performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    // ── Menus ───────────────────────────────────────────────────────────────────────────────────

    @Test
    fun `the songbook picker`() = shoot("songbook_menu", rootIndex = 1) {
        onNodeWithText("Hymnal").performClick()
        waitForIdle()
    }

    /** "Add New…" turns the read-only songbook into a field to type a new book's name into. */
    @Test
    fun `naming a new songbook`() = shoot("songbook_new") {
        onNodeWithText("Hymnal").performClick()
        waitForIdle()
        onAllNodesWithText(ADD_NEW)[0].performClick()
        waitForIdle()
    }

    // ── Fixtures ────────────────────────────────────────────────────────────────────────────────

    private fun amazingGrace() = SongItem(
        number = "42",
        title = "Amazing Grace",
        songbook = "Hymnal",
        tune = "New Britain",
        author = "John Newton",
        composer = "Traditional",
        ccliNumber = "22025",
        lyrics = listOf(
            "[Verse 1]",
            "Amazing grace how sweet the sound",
            "That saved a wretch like me",
            "I once was lost but now am found",
            "Was blind but now I see",
            "",
            "{Chorus}",
            "Praise the Lord, praise the Lord",
            "Let the earth hear His voice",
        ),
        sourceFile = "/songs/hymnal/42.sps",
    )

    private fun arranged() = amazingGrace().copy(
        lyrics = amazingGrace().lyrics +
            listOf("", "[Verse 2]", "'Twas grace that taught my heart to fear", "And grace my fears relieved"),
        sectionOrder = listOf("[Verse 1]", "{Chorus}", "[Verse 2]", "{Chorus}", "{Chorus}"),
        notes = "Capo 2 for the band. Piano intro, 4 bars.",
        sectionNotes = mapOf("[Verse 1]" to "Piano only", "{Chorus}" to "Full band"),
    )

    private fun withChords() = amazingGrace().copy(
        lyrics = listOf(
            "[Verse 1]",
            "A[G]mazing grace how [G7]sweet the [C]sound",
            "That [G]saved a wretch like [D]me",
            "",
            "{Chorus}",
            "[C]Praise the Lord, [G]praise the Lord",
            "",
            "(Bridge)",
            "Let the [Em]earth hear His [D]voice",
        ),
    )

    private fun bilingual() = amazingGrace().copy(
        secondaryTitle = "Sublime Gracia",
        secondaryLyrics = listOf(
            "[Verse 1]",
            "Sublime gracia del Señor",
            "Que a un pecador salvó",
            "",
            "{Chorus}",
            "Alabad al Señor, alabad al Señor",
        ),
    )

    private fun splitChorus() = amazingGrace().copy(
        lyrics = listOf(
            "[Verse 1]",
            "Amazing grace how sweet the sound",
            "That saved a wretch like me",
            "",
            "{Chorus}",
            "Praise the Lord, praise the Lord",
            "Let the earth hear His voice",
            "[---]",
            "Praise the Lord, praise the Lord",
            "Let the people rejoice",
        ),
    )

    private fun secondVoice() = amazingGrace().copy(
        lyrics = listOf(
            "[Verse 1]",
            "Amazing grace how sweet the sound",
            "2>That saved a wretch like me",
            "I once was lost but now am found",
            "Was blind but 2>(now I see)",
            "",
            "{Chorus}",
            "Praise the Lord, praise the Lord",
            "[voice: 2]",
            "Let the earth hear His voice",
        ),
    )

    private fun thirdVoice() = amazingGrace().copy(
        title = "Liturgy",
        lyrics = listOf(
            "[Verse 1]",
            "The Lord be with you.",
            "2>And also with you.",
            "3>Lift up your hearts.",
            "Lord, have mercy. 2>(Christ, have mercy.) 3>(Lord, have mercy.)",
            "",
            "[Verse 2]",
            "[voice: 3]",
            "Amen. Amen.",
        ),
    )

    private fun wedding() = amazingGrace().copy(
        title = "Wedding vows",
        lyrics = listOf(
            "[Verse 1]",
            "Ben, will you take Anna to be your wife?",
            "#4DABF7>I will.",
            "#F783AC>I, Anna, take you, Ben,",
            "Will you all support them? 2>(We will.)",
            "[color: #F783AC]",
            "I give you this ring.",
        ),
    )

    private fun sparse() = amazingGrace().copy(tune = "", author = "", composer = "", ccliNumber = "")

    private fun blankSong() =
        SongItem(number = "", title = "", songbook = "", lyrics = emptyList(), sourceFile = "")

    private companion object {
        const val SECTION = "editSongDialog"

        val DUSK = SongBackground(
            type = SongBackgroundType.GRADIENT,
            color = "#131a3a",
            colorEnd = "#3a2352",
            dim = 25,
            blur = 3,
        )
        val BAND = SongBackground(type = SongBackgroundType.COLOR, color = "#2a1130", dim = 65)

        const val SECONDARY_PANE = "Language 2"

        /** A full-screen output and a lower-third one, so the Output tab shows both previews. */
        val OUTPUTS = AppSettings(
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
        const val ADD_NEW = "New song book…"
    }
}
