@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.liveoutput.screenshot

import androidx.compose.foundation.layout.size
import org.churchpresenter.core.models.songs.SectionTranslation
import org.churchpresenter.core.models.text.TextBackdrop
import org.churchpresenter.core.models.text.TextOutline
import org.churchpresenter.presenter.BiblePresenter
import org.churchpresenter.presenter.SongPresenter
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BackgroundConfig
import org.churchpresenter.settings.BackgroundSettings
import org.churchpresenter.settings.BibleSettings
import org.churchpresenter.settings.SongCreditStyle
import org.churchpresenter.settings.SongSectionLabel
import org.churchpresenter.settings.SongSettings
import org.churchpresenter.settings.utils.Constants
import kotlin.test.Test

/**
 * What the congregation sees, full screen — every variation the two main surfaces have.
 *
 * **One image per state, not two.** The rest of the screenshot suite stacks a light and a dark render
 * of each state, because those surfaces follow the operator's theme. These do not: the audience
 * screen is drawn from `SongSettings`/`BibleSettings`/`BackgroundSettings` and looks the same
 * whichever theme the operator has chosen. Stacking would write the same picture twice.
 *
 * Rendered at 1920x1080, which is what these surfaces are drawn onto in practice — and it matters
 * here more than elsewhere, because auto-fit sizes the text against the space it is given.
 *
 * Lower-third variants live in `PresenterScreenshotTest`; this file is the full-screen half, and
 * the title slide's states are `PresenterTitleSlideScreenshotTest`.
 */
class PresenterFullScreenScreenshotTest : PresenterFullScreenStage() {

    // ── The backdrop and the outline, on a real output ──────────────────────────────────────────
    //
    // Neither had a picture anywhere before these. `TextBackdrop` appeared in exactly one committed
    // image -- the Announcements *tab's* preview -- and `TextOutline` in none at all, so the band
    // behind a verse, the box around it and the stroke on its glyphs were only ever reviewed as
    // geometry assertions. They are also the two features most likely to break quietly on a
    // fit-scale change, since both add visual size the fit search does not measure.

    @Test
    fun `a verse on a line backdrop`() = shoot("bible_text_backdrop") {
        BiblePresenter(
            selectedVerses = listOf(verse()),
            // Not black: the presenter's own background is black, so a black band is a picture of
            // nothing and would have reviewed as "the backdrop does not draw".
            appSettings = withBibleTextBackdrop(LINE_PLATE),
        )
    }

    @Test
    fun `a verse in a bordered box`() = shoot("bible_text_backdrop_border") {
        BiblePresenter(
            selectedVerses = listOf(verse()),
            appSettings = withBibleTextBackdrop(BORDER_BOX),
        )
    }

    // Two of them, because the pair share one `translationBlock` and a plate drawn per line reads
    // quite differently stacked than it does alone -- and because the fit search that sizes them
    // measures text without its backdrop, so a stack is where a plate is most likely to overrun.

    @Test
    fun `two translations on a plate`() = shoot("bible_two_translations_backdrop") {
        BiblePresenter(
            selectedVerses = listOf(verse(), verseRu()),
            appSettings = twoTranslationsWith(LINE_PLATE),
        )
    }

    @Test
    fun `two translations in a bordered box`() = shoot("bible_two_translations_border") {
        BiblePresenter(
            selectedVerses = listOf(verse(), verseRu()),
            appSettings = twoTranslationsWith(BORDER_BOX),
        )
    }

    @Test
    fun `bilingual lyrics on a plate`() = shoot("song_bilingual_backdrop") {
        SongPresenter(
            lyricSection = song(secondary = SECONDARY_LINES),
            appSettings = AppSettings(songSettings = SongSettings(lyricsBackdrop = LINE_PLATE)),
        )
    }

    @Test
    fun `bilingual lyrics in a bordered box`() = shoot("song_bilingual_border") {
        SongPresenter(
            lyricSection = song(secondary = SECONDARY_LINES),
            appSettings = AppSettings(songSettings = SongSettings(lyricsBackdrop = BORDER_BOX)),
        )
    }

    /**
     * Lyrics on a plate with **one width for every line** — issue #643.
     *
     * Its own picture because it is the one backdrop setting that reaches song lyrics through a
     * different painter from everything else. Lyrics are the app's only block whose lines are
     * separate `Text`s, so each line used to be asked on its own what the widest line was and
     * answered "me"; the setting did nothing here while working everywhere text is one `Text`.
     * A ragged three-line verse is the sample, because a squared-off one says nothing.
     */
    @Test
    fun `lyrics on a plate of one width`() = shoot("song_backdrop_uniform") {
        SongPresenter(
            lyricSection = song(lines = RAGGED_LINES),
            appSettings = AppSettings(
                songSettings = SongSettings(
                    lyricsBackdrop = LINE_PLATE.copy(lineBackgroundUniformWidth = true),
                ),
            ),
        )
    }

    /** The same verse with each band on its own line's width, so the pair reads as one statement. */
    @Test
    fun `lyrics on a plate per line`() = shoot("song_backdrop_ragged") {
        SongPresenter(
            lyricSection = song(lines = RAGGED_LINES),
            appSettings = AppSettings(songSettings = SongSettings(lyricsBackdrop = LINE_PLATE)),
        )
    }

    /**
     * The gap the backdrop-clipping audit named, and the reason it went unnoticed for so long: every
     * bordered picture in the set used the **default centred** alignment, and every left-aligned
     * picture carried no backdrop. No image anywhere paired the two — which is precisely the
     * configuration the clipping bug needed, because centred text is narrower than its box and the
     * plate had somewhere to go.
     *
     * The Bible's own bordered shots are already left-aligned, that being its default. The lyrics'
     * are not: songs centre by default, which is why they looked right while the Bible did not.
     */
    @Test
    fun `lyrics aligned left in a bordered box`() = shoot("song_lyrics_border_left") {
        SongPresenter(
            lyricSection = song(),
            appSettings = AppSettings(
                songSettings = SongSettings(
                    lyricsBackdrop = BORDER_BOX,
                    lyricsHorizontalAlignment = Constants.LEFT,
                ),
            ),
        )
    }

    @Test
    fun `a verse with an outline on its glyphs`() = shoot("bible_text_outline") {
        BiblePresenter(
            selectedVerses = listOf(verse()),
            appSettings = withBibleTextOutline(TextOutline(enabled = true, width = 6, color = "#101820")),
        )
    }

    @Test
    fun `lyrics with an outline on their glyphs`() = shoot("song_lyrics_outline") {
        SongPresenter(
            lyricSection = song(),
            appSettings = AppSettings(
                songSettings = SongSettings(
                    outlines = SongSettings().outlines.copy(
                        lyrics = TextOutline(enabled = true, width = 6, color = "#101820"),
                    ),
                ),
            ),
        )
    }

    // ── The section label (#613) ────────────────────────────────────────────────────────────────

    @Test
    fun `the section label above the lyrics`() = shoot("song_section_label") {
        SongPresenter(lyricSection = song(), appSettings = withSectionLabel(SongSectionLabel(enabled = true)))
    }

    @Test
    fun `the section label styled and positioned`() = shoot("song_section_label_styled") {
        // Bold, stroked, left-aligned and held under the lyrics -- none of which it could do before
        // #613, when it drew with a hard-coded plain style and sat centred at the top of the column.
        SongPresenter(
            lyricSection = song(),
            appSettings = withSectionLabel(
                SongSectionLabel(
                    enabled = true,
                    fullScreen = SongCreditStyle(
                        fontType = "",
                        fontSize = 44,
                        color = "#FFD54F",
                        bold = true,
                        italic = true,
                        outline = TextOutline(enabled = true, width = 4, color = "#101820"),
                        horizontalAlignment = Constants.LEFT,
                    ),
                    position = Constants.BELOW_LYRICS,
                ),
            ),
        )
    }

    // ── Songs: what is on the slide ─────────────────────────────────────────────────────────────

    @Test
    fun `a verse`() = shoot("song") { SongPresenter(lyricSection = song(), appSettings = AppSettings()) }

    /**
     * A later verse with title and number set to every page. On verse 1 this is what the default
     * (first page) shows anyway, so it is shot where the default would hide them.
     */
    @Test
    fun `a later verse keeps its title and number on every page`() = shoot("song_title_and_number") {
        SongPresenter(
            lyricSection = song(header = "[Verse 2]", lines = VERSE_TWO_LINES),
            appSettings = songSettings(
                titleDisplay = Constants.EVERY_PAGE,
                titlePosition = Constants.ABOVE_VERSE,
                showNumber = Constants.EVERY_PAGE,
            ),
        )
    }

    @Test
    fun `neither title nor number`() = shoot("song_bare") {
        SongPresenter(
            lyricSection = song(),
            appSettings = songSettings(titleDisplay = Constants.NONE, showNumber = Constants.NONE),
        )
    }

    @Test
    fun `a chorus`() = shoot("song_chorus") {
        SongPresenter(
            lyricSection = song(
                header = "{Chorus}",
                type = Constants.SECTION_TYPE_CHORUS,
                lines = listOf("Praise the Lord, praise the Lord", "Let the earth hear His voice"),
            ),
            appSettings = AppSettings(),
        )
    }

    /** Long enough that auto-fit has to shrink it to fit the frame. */
    @Test
    fun `a long verse`() = shoot("song_long_verse") {
        SongPresenter(lyricSection = song(lines = LONG_VERSE), appSettings = AppSettings())
    }

    /** One line at a time, which is what a congregation reading along gets. */
    @Test
    fun `one line at a time`() = shoot("song_line_by_line") {
        SongPresenter(
            lyricSection = song(lines = LONG_VERSE),
            appSettings = songSettings(fullscreenDisplayMode = Constants.SONG_DISPLAY_MODE_LINE),
            displayLineIndex = 1,
        )
    }

    @Test
    fun `the look-ahead the band sees`() = shoot("song_look_ahead") {
        SongPresenter(lyricSection = song(), appSettings = AppSettings(), lookAheadEnabled = true)
    }

    // ── Songs: chord charts ─────────────────────────────────────────────────────────────────────

    @Test
    fun `a verse as a chord chart`() = shoot("song_chords") {
        SongPresenter(
            lyricSection = song(chords = CHORD_LINES),
            appSettings = AppSettings(),
            showChords = true,
        )
    }

    /** The chords take their own configured colour; the words keep the lyric colour. */
    @Test
    fun `chords in their own colour`() = shoot("song_chords_coloured") {
        SongPresenter(
            lyricSection = song(chords = CHORD_LINES),
            appSettings = songSettings(lyricsColor = "#FFFFFF", lyricsChordColor = "#FFD54F"),
            showChords = true,
        )
    }

    /** Aligned left, to show the chart lands where the lyrics are configured to land. */
    @Test
    fun `a chord chart aligned left`() = shoot("song_chords_align_left") {
        SongPresenter(
            lyricSection = song(chords = CHORD_LINES),
            appSettings = songSettings(lyricsHorizontalAlignment = Constants.LEFT),
            showChords = true,
        )
    }

    /** Line-at-a-time: the chart is sliced the way the words are — the one line, with its chords. */
    @Test
    fun `a chord chart follows line-at-a-time`() = shoot("song_chords_line_mode") {
        SongPresenter(
            lyricSection = song(chords = CHORD_LINES),
            appSettings = songSettings(fullscreenDisplayMode = Constants.SONG_DISPLAY_MODE_LINE),
            displayLineIndex = 1,
            showChords = true,
        )
    }

    /**
     * Line-at-a-time with look-ahead: two rows either way, and no folded intro row.
     *
     * Look-ahead brings its own display mode with it, which is why this sets
     * `lookAheadDisplayMode` rather than the full-screen one.
     */
    @Test
    fun `a chord chart follows the look-ahead`() = shoot("song_chords_look_ahead") {
        SongPresenter(
            lyricSection = song(chords = INTRO_AND_CHORD_LINES),
            appSettings = AppSettings(
                songSettings = SongSettings(lookAheadDisplayMode = Constants.SONG_DISPLAY_MODE_LINE),
            ),
            displayLineIndex = 0,
            lookAheadEnabled = true,
            allLyricSections = listOf(song(chords = INTRO_AND_CHORD_LINES)),
            displaySectionIndex = 0,
            showChords = true,
        )
    }

    /** The whole section, where the folded intro row does belong. */
    @Test
    fun `a chord chart carrying a folded intro`() = shoot("song_chords_folded_intro") {
        SongPresenter(
            lyricSection = song(chords = INTRO_AND_CHORD_LINES),
            appSettings = AppSettings(),
            showChords = true,
        )
    }

    // ── Songs: two languages ────────────────────────────────────────────────────────────────────

    @Test
    fun `both languages, side by side`() = shoot("song_bilingual_side_by_side") {
        SongPresenter(
            lyricSection = song(secondary = SECONDARY_LINES),
            appSettings = songSettings(
                fullscreenLanguageDisplay = Constants.SONG_LANG_BOTH,
                bilingualLayout = Constants.BILINGUAL_SIDE_BY_SIDE,
            ),
        )
    }

    @Test
    fun `both languages, stacked`() = shoot("song_bilingual_stacked") {
        SongPresenter(
            lyricSection = song(secondary = SECONDARY_LINES),
            appSettings = songSettings(
                fullscreenLanguageDisplay = Constants.SONG_LANG_BOTH,
                bilingualLayout = Constants.BILINGUAL_TOP_BOTTOM,
            ),
        )
    }

    @Test
    fun `the second language alone`() = shoot("song_secondary_only") {
        SongPresenter(
            lyricSection = song(secondary = SECONDARY_LINES),
            appSettings = songSettings(fullscreenLanguageDisplay = Constants.SONG_LANG_SECONDARY),
        )
    }

    // ── Songs: four languages ───────────────────────────────────────────────────────────────────

    /** The song in all four of its languages, the primary first. */
    private fun fourLanguageSong() = song().copy(
        translations = listOf(
            SectionTranslation(lines = SECONDARY_LINES),
            SectionTranslation(lines = THIRD_LINES),
            SectionTranslation(lines = FOURTH_LINES),
        ),
    )

    @Test
    fun `all four languages, side by side`() = shoot("song_four_languages_side_by_side") {
        SongPresenter(
            lyricSection = fourLanguageSong(),
            appSettings = songSettings(
                fullscreenLanguageDisplay = Constants.SONG_LANG_BOTH,
                bilingualLayout = Constants.BILINGUAL_SIDE_BY_SIDE,
            ),
        )
    }

    @Test
    fun `all four languages, stacked`() = shoot("song_four_languages_stacked") {
        SongPresenter(
            lyricSection = fourLanguageSong(),
            appSettings = songSettings(
                fullscreenLanguageDisplay = Constants.SONG_LANG_BOTH,
                bilingualLayout = Constants.BILINGUAL_TOP_BOTTOM,
            ),
        )
    }

    @Test
    fun `the third language alone`() = shoot("song_third_only") {
        SongPresenter(
            lyricSection = fourLanguageSong(),
            appSettings = songSettings(fullscreenLanguageDisplay = Constants.SONG_LANG_THIRD),
        )
    }

    @Test
    fun `the fourth language alone`() = shoot("song_fourth_only") {
        SongPresenter(
            lyricSection = fourLanguageSong(),
            appSettings = songSettings(fullscreenLanguageDisplay = Constants.SONG_LANG_FOURTH),
        )
    }

    // ── Songs: how it is typeset ────────────────────────────────────────────────────────────────

    @Test
    fun `styled lyrics`() = shoot("song_styled") {
        SongPresenter(
            lyricSection = song(),
            appSettings = songSettings(
                lyricsColor = "#FFD54F",
                lyricsBold = true,
                lyricsItalic = true,
                lyricsShadow = true,
            ),
        )
    }

    @Test
    fun `underlined lyrics`() =
        shoot("song_underlined") {
            SongPresenter(
                lyricSection = song(),
                appSettings = songSettings(lyricsUnderline = true),
            )
        }

    @Test
    fun `aligned left`() = shoot("song_align_left") {
        SongPresenter(lyricSection = song(), appSettings = songSettings(lyricsHorizontalAlignment = Constants.LEFT))
    }

    @Test
    fun `aligned right`() = shoot("song_align_right") {
        SongPresenter(lyricSection = song(), appSettings = songSettings(lyricsHorizontalAlignment = Constants.RIGHT))
    }

    @Test
    fun `sitting at the top`() = shoot("song_top") {
        SongPresenter(lyricSection = song(), appSettings = songSettings(lyricsAlignment = Constants.TOP))
    }

    @Test
    fun `sitting at the bottom`() = shoot("song_bottom") {
        SongPresenter(lyricSection = song(), appSettings = songSettings(lyricsAlignment = Constants.BOTTOM))
    }

    /** Auto-fit off, so the configured size stands whether or not it fits. */
    @Test
    fun `a fixed font size`() = shoot("song_fixed_size") {
        SongPresenter(
            lyricSection = song(lines = LONG_VERSE),
            appSettings = songSettings(lyricsFontSizeAutoFit = false, lyricsFontSize = 40),
        )
    }

    @Test
    fun `wide margins`() = shoot("song_wide_margins") {
        SongPresenter(
            lyricSection = song(lines = LONG_VERSE),
            appSettings = songSettings(marginLeft = 400, marginRight = 400, marginTop = 200, marginBottom = 200),
        )
    }

    // ── The title and number, which carry their own size and colour ─────────────────────────────
    // Independently configurable from the lyrics, and the commonest reason a slide reads badly is a
    // number or title set to the same weight as the words it sits beside.

    @Test
    fun `a number set apart from the lyrics`() = shoot("song_number_styled") {
        SongPresenter(
            lyricSection = song(),
            appSettings = songSettings(
                showNumber = Constants.EVERY_PAGE,
                songNumberColor = "#FFD54F",
                songNumberFontSize = 140,
                songNumberBold = true,
            ),
        )
    }

    /** The number small and quiet at the other corner, rather than large in the default one. */
    @Test
    fun `a small number in the opposite corner`() = shoot("song_number_small") {
        SongPresenter(
            lyricSection = song(),
            appSettings = songSettings(
                showNumber = Constants.EVERY_PAGE,
                songNumberColor = "#8A8A94",
                songNumberFontSize = 28,
                songNumberCorner = Constants.TOP_LEFT,
            ),
        )
    }

    // ── The corner the number is pinned to ──────────────────────────────────────────────────────
    // The default is the bottom right, which every shot above already carries. These are the three
    // other corners and the row a number falls back into with no corner at all -- and each is shot
    // with the title above the verse, because clearing the title's row is the point of a corner.

    @Test
    fun `the number in the top left corner`() = shoot("song_number_corner_top_left") {
        SongPresenter(
            lyricSection = song(),
            appSettings = songSettings(
                titleDisplay = Constants.EVERY_PAGE,
                titlePosition = Constants.ABOVE_VERSE,
                showNumber = Constants.EVERY_PAGE,
                songNumberCorner = Constants.TOP_LEFT,
                songNumberColor = "#FFD54F",
            ),
        )
    }

    @Test
    fun `the number in the top right corner, beside the title's row`() =
        shoot("song_number_corner_top_right") {
            SongPresenter(
                lyricSection = song(),
                appSettings = songSettings(
                    titleDisplay = Constants.EVERY_PAGE,
                    titlePosition = Constants.ABOVE_VERSE,
                    showNumber = Constants.EVERY_PAGE,
                    songNumberCorner = Constants.TOP_RIGHT,
                    songNumberColor = "#FFD54F",
                ),
            )
        }

    @Test
    fun `the number in the bottom left corner`() = shoot("song_number_corner_bottom_left") {
        SongPresenter(
            lyricSection = song(),
            appSettings = songSettings(
                titleDisplay = Constants.EVERY_PAGE,
                titlePosition = Constants.ABOVE_VERSE,
                showNumber = Constants.EVERY_PAGE,
                songNumberCorner = Constants.BOTTOM_LEFT,
                songNumberColor = "#FFD54F",
            ),
        )
    }

    /** No corner: the number goes back into the row the title is in, ahead of it. */
    @Test
    fun `the number sharing the title's row`() = shoot("song_number_in_title_row") {
        SongPresenter(
            lyricSection = song(),
            appSettings = songSettings(
                titleDisplay = Constants.EVERY_PAGE,
                titlePosition = Constants.ABOVE_VERSE,
                showNumber = Constants.EVERY_PAGE,
                songNumberCorner = Constants.NONE,
                songNumberPosition = Constants.ABOVE_VERSE,
                songNumberHorizontalAlignment = Constants.CENTER,
                songNumberColor = "#FFD54F",
                songNumberFontSize = 44,
            ),
        )
    }

    @Test
    fun `a title set apart from the lyrics`() = shoot("song_title_styled") {
        SongPresenter(
            lyricSection = song(),
            appSettings = songSettings(
                titleDisplay = Constants.EVERY_PAGE,
                titlePosition = Constants.ABOVE_VERSE,
                titleColor = "#90CAF9",
                titleFontSize = 44,
                titleBold = true,
            ),
        )
    }

    /** A number large enough to run out of its corner — what overflow does to it. */
    @Test
    fun `a number too large for its corner`() = shoot("song_number_overflow") {
        SongPresenter(
            lyricSection = song(),
            appSettings = songSettings(
                showNumber = Constants.EVERY_PAGE,
                songNumberFontSize = 400,
                songNumberColor = "#FFD54F",
            ),
        )
    }

    /** A title longer than the frame at a size that will not shrink. */
    @Test
    fun `a title too long for the frame`() = shoot("song_title_overflow") {
        SongPresenter(
            lyricSection = song().copy(title = LONG_TITLE),
            appSettings = songSettings(
                titleDisplay = Constants.EVERY_PAGE,
                titlePosition = Constants.ABOVE_VERSE,
                titleFontSize = 120,
            ),
        )
    }

    /** Title and number over a photograph with their own shadows — the legibility case. */
    @Test
    fun `title and number shadowed over a photograph`() = shoot("song_title_number_shadow_on_image") {
        SongPresenter(
            lyricSection = song(),
            appSettings = songSettings(
                titleDisplay = Constants.EVERY_PAGE,
                titlePosition = Constants.ABOVE_VERSE,
                titleColor = "#FFD54F",
                titleShadow = true,
                showNumber = Constants.EVERY_PAGE,
                songNumberShadow = true,
                lyricsShadow = true,
            ).copy(backgroundSettings = BackgroundSettings(songBackground = imageBackground())),
        )
    }

    /** The same over a photograph with every shadow off, for the comparison. */
    @Test
    fun `title and number unshadowed over a photograph`() = shoot("song_title_number_on_image") {
        SongPresenter(
            lyricSection = song(),
            appSettings = songSettings(
                titleDisplay = Constants.EVERY_PAGE,
                titlePosition = Constants.ABOVE_VERSE,
                titleColor = "#FFD54F",
                showNumber = Constants.EVERY_PAGE,
            ).copy(backgroundSettings = BackgroundSettings(songBackground = imageBackground())),
        )
    }

    // ── Songs: what is behind the words ─────────────────────────────────────────────────────────

    @Test
    fun `on a colour`() = shoot("song_background_colour") {
        SongPresenter(
            lyricSection = song(),
            appSettings = songBackground(BackgroundConfig(backgroundColor = "#1B2A5B")),
        )
    }

    @Test
    fun `on a gradient`() = shoot("song_background_gradient") {
        SongPresenter(
            lyricSection = song(),
            appSettings = songBackground(
                BackgroundConfig(
                    backgroundType = Constants.BACKGROUND_GRADIENT,
                    backgroundColor = "#1B2A5B",
                    gradientEnabled = true,
                    gradientTopColor = "#7B3FA6",
                    gradientTopOpacity = 0.8f,
                    gradientBottomColor = "#000000",
                    gradientBottomOpacity = 0.9f,
                ),
            ),
        )
    }

    @Test
    fun `on a photograph`() = shoot("song_background_image") {
        SongPresenter(
            lyricSection = song(),
            appSettings = songBackground(
                BackgroundConfig(backgroundType = Constants.BACKGROUND_IMAGE, backgroundImage = photo().absolutePath),
            ),
        )
    }

    /** Blanking paints black on a projector, so it is shot against a coloured slide to be visible. */
    @Test
    fun `with the background suppressed`() = shoot("song_no_background") {
        SongPresenter(lyricSection = song(), appSettings = colouredSong(), showBackground = false)
    }

    // ── Shadow, which is what makes words readable over a picture ───────────────────────────────

    @Test
    fun `words over a photograph, with a shadow`() = shoot("song_shadow_on_image") {
        SongPresenter(
            lyricSection = song(),
            appSettings = songSettings(lyricsShadow = true).copy(
                backgroundSettings = BackgroundSettings(songBackground = imageBackground()),
            ),
        )
    }

    /** The shadow's own settings — a larger, more opaque, coloured one. */
    @Test
    fun `a heavy coloured shadow`() = shoot("song_shadow_heavy") {
        SongPresenter(
            lyricSection = song(),
            appSettings = songSettings(
                lyricsShadow = true,
                lyricsShadowColor = "#1B2A5B",
                lyricsShadowSize = 300,
                lyricsShadowOpacity = 100,
            ).copy(backgroundSettings = BackgroundSettings(songBackground = imageBackground())),
        )
    }

    @Test
    fun `scripture over a photograph, with a shadow`() = shoot("bible_shadow_on_image") {
        BiblePresenter(
            selectedVerses = listOf(verse()),
            appSettings = bibleSettings(textShadow = true).copy(
                backgroundSettings = BackgroundSettings(bibleBackground = imageBackground()),
            ),
        )
    }

    // ── Very large text ─────────────────────────────────────────────────────────────────────────

    /** Auto-fit off at 160pt: the size the operator asked for, whether or not it fits. */
    @Test
    fun `a very large fixed size`() = shoot("song_huge_fixed") {
        SongPresenter(
            lyricSection = song(),
            appSettings = songSettings(lyricsFontSizeAutoFit = false, lyricsFontSize = 160),
        )
    }

    /** The same size against a whole verse — what overflow looks like when nothing shrinks it. */
    @Test
    fun `a very large fixed size overflowing`() = shoot("song_huge_fixed_overflow") {
        SongPresenter(
            lyricSection = song(lines = LONG_VERSE),
            appSettings = songSettings(lyricsFontSizeAutoFit = false, lyricsFontSize = 160),
        )
    }

    /** Auto-fit with its ceiling raised — how large it will grow a short line on its own. */
    @Test
    fun `auto-fit given a high ceiling`() = shoot("song_huge_autofit") {
        SongPresenter(
            lyricSection = song(lines = listOf("Amazing grace")),
            appSettings = songSettings(lyricsMaxFontSize = 220),
        )
    }

    @Test
    fun `very large scripture`() = shoot("bible_huge") {
        BiblePresenter(selectedVerses = listOf(verse()), appSettings = bibleSettings(textFontSize = 160))
    }

    // ── Songs: the broadcast outputs ────────────────────────────────────────────────────────────

    // Shot against coloured text on a coloured ground: the default white-on-black slide rasterises
    // identically down all three roles, so a fill/key pair taken from it would say nothing.

    /** Fill carries the colours — byte for byte what the normal output shows, so that is not shot twice. */
    @Test
    fun `the fill signal`() = shoot("song_fill") {
        SongPresenter(lyricSection = song(), appSettings = colouredSong(), outputRole = Constants.OUTPUT_ROLE_FILL)
    }

    /** The key signal: a white matte of the same words for a hardware keyer. */
    @Test
    fun `the key signal`() = shoot("song_key") {
        SongPresenter(lyricSection = song(), appSettings = colouredSong(), outputRole = Constants.OUTPUT_ROLE_KEY)
    }

    @Test
    fun `mid-crossfade`() = shoot("song_crossfade") {
        SongPresenter(lyricSection = song(), appSettings = AppSettings(), transitionAlpha = 0.4f)
    }
}
