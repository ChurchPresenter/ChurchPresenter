@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.liveoutput.screenshot

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.alexzhirkevich.compottie.LottieComposition
import org.churchpresenter.announcements.presenter.AnnouncementsPresenter
import org.churchpresenter.canvas.ScenePresenter
import org.churchpresenter.core.models.bible.SelectedVerse
import org.churchpresenter.core.models.dictionary.StrongsEntry
import org.churchpresenter.core.models.presentation.AnimationType
import org.churchpresenter.core.models.qa.Question
import org.churchpresenter.core.models.qa.QuestionStatus
import org.churchpresenter.core.models.scene.Scene
import org.churchpresenter.core.models.scene.SceneSource
import org.churchpresenter.core.models.scene.SourceTransform
import org.churchpresenter.core.models.songs.LyricSection
import org.churchpresenter.core.models.songs.SectionTranslation
import org.churchpresenter.core.models.stt.STTSegment
import org.churchpresenter.core.models.text.TextBackdrop
import org.churchpresenter.core.models.text.TextOutline
import org.churchpresenter.dictionary.presenter.DictionaryPresenter
import org.churchpresenter.liveoutput.LottieFrame
import org.churchpresenter.lowerthird.presenter.LowerThirdPresenter
import org.churchpresenter.presenter.BiblePresenter
import org.churchpresenter.presenter.SongPresenter
import org.churchpresenter.qa.presenter.QAPresenter
import org.churchpresenter.qa.presenter.QAQRCodePresenter
import org.churchpresenter.settings.AnnouncementsSettings
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BackgroundConfig
import org.churchpresenter.settings.BackgroundSettings
import org.churchpresenter.settings.BibleSettings
import org.churchpresenter.settings.BibleTranslationSettings
import org.churchpresenter.settings.DictionarySettings
import org.churchpresenter.settings.QASettings
import org.churchpresenter.settings.STTSettings
import org.churchpresenter.settings.SongSettings
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.screenshot.PinnedFonts
import org.churchpresenter.sharedui.screenshot.SCREENSHOT_ROOT
import org.churchpresenter.sharedui.screenshot.captureTo
import org.churchpresenter.slides.presenter.PicturePresenter
import org.churchpresenter.slides.presenter.PresentationPresenter
import org.churchpresenter.stt.presenter.STTPresenter
import org.jetbrains.skia.Bitmap
import java.awt.Color
import java.awt.GradientPaint
import java.awt.image.BufferedImage
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.imageio.ImageIO
import kotlin.test.Test
import androidx.compose.ui.graphics.Color as ComposeColor

/**
 * The portrait/mobile-aspect counterpart of [PresenterFullScreenScreenshotTest] -- every one of its
 * states, re-rendered on a 1080x1920 output instead of 1920x1080.
 *
 * The point is not new states, it is proving the *same* state does not run off the edge of a tall
 * narrow output: nothing in the suite exercised that before this file existed, since every presenter
 * screenshot elsewhere is a fixed 1920x1080 box. `PresenterOverflowTest` and `PresenterBackgroundTest`
 * (in `presenter/`, not screenshot-based) cover the same property without a picture.
 *
 * One image per state, not two, for the same reason as the landscape file: the audience screen is
 * drawn from settings and looks the same whichever theme the operator has chosen.
 *
 * The band content ([SongPresenter]/[BiblePresenter] with `isLowerThird = true`) is
 * [PresenterPortraitLowerThirdScreenshotTest], mirroring the landscape split between this file and
 * [PresenterLowerThirdScreenshotTest]. The media and website presenters are not here for the same
 * reason they are absent from [PresenterScreenshotTest]: one needs a live `LocalMediaViewModel`, the
 * other a JCEF browser engine, neither of which this suite constructs.
 */
@Suppress("LargeClass")
class PresenterPortraitFullScreenScreenshotTest {

    /** A portrait output -- the shape the fix in this change is about. */
    private val screen = Modifier.size(1080.dp, 1920.dp)

    private fun shoot(name: String, content: @Composable () -> Unit) =
        runDesktopComposeUiTest(width = 1080, height = 1920) {
            setContent { PinnedFonts { MaterialTheme { Box(screen) { content() } } } }
            waitForIdle()
            if (photoRequested) awaitPhoto()
            capture(name)
        }

    /** Set by [photo]: the state draws a picture, decoded off the UI thread. */
    private var photoRequested = false

    /**
     * Waits until the photo is on screen. It decodes on `Dispatchers.IO`, which `waitForIdle` does not
     * wait for, so without this the capture races the decode and can show the black behind it. The
     * photo is the only blue in these states: the text is white and the backdrops grey or black.
     */
    private fun ComposeUiTest.awaitPhoto() {
        waitUntil(timeoutMillis = PHOTO_TIMEOUT_MS) {
            val pixels = onRoot().captureToImage().toPixelMap()
            (0 until pixels.width step PHOTO_PROBE_STEP).any { x ->
                (0 until pixels.height step PHOTO_PROBE_STEP).any { y ->
                    pixels[x, y].let { it.blue - it.red > PHOTO_BLUE_MARGIN }
                }
            }
        }
    }

    private fun ComposeUiTest.capture(name: String) {
        captureTo(File("$SCREENSHOT_ROOT/$SECTION/$name.png"))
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

    // ── The backdrop and the stroke, in portrait ────────────────────────────────────────────────
    //
    // Neither portrait suite had a single text-backdrop or outline state. That is the worst gap of
    // the set: a plate is drawn outside the text's own box on purpose and is only cut off when an
    // ancestor clips *and* the text fills that box — and a narrow frame is what makes a line of
    // scripture fill it. Landscape leaves slack at the end of a line; portrait does not.

    @Test
    fun `a verse on a plate`() = shoot("bible_text_backdrop") {
        BiblePresenter(selectedVerses = listOf(verse()), appSettings = withBibleTextBackdrop(LINE_PLATE))
    }

    @Test
    fun `a verse in a bordered box`() = shoot("bible_text_backdrop_border") {
        BiblePresenter(selectedVerses = listOf(verse()), appSettings = withBibleTextBackdrop(BORDER_BOX))
    }

    /**
     * Two translations bordered, which is the state that made the clipping unmistakable on a wide
     * screen: the English box lost its left edge and the Russian one — being wider — lost both and
     * drew as two horizontal rules with nothing joining them. Narrower here, so worse.
     */
    @Test
    fun `two translations in a bordered box`() = shoot("bible_two_translations_border") {
        BiblePresenter(
            selectedVerses = listOf(verse(), verseRu()),
            appSettings = withBibleTextBackdrop(BORDER_BOX, count = 2),
        )
    }

    @Test
    fun `lyrics on a plate`() = shoot("song_backdrop") {
        SongPresenter(
            lyricSection = song(),
            appSettings = AppSettings(songSettings = SongSettings(lyricsBackdrop = LINE_PLATE)),
        )
    }

    @Test
    fun `lyrics in a bordered box`() = shoot("song_backdrop_border") {
        SongPresenter(
            lyricSection = song(),
            appSettings = AppSettings(songSettings = SongSettings(lyricsBackdrop = BORDER_BOX)),
        )
    }

    /** Left-aligned *and* bordered: the pairing no image anywhere made before this batch. */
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
        BiblePresenter(selectedVerses = listOf(verse()), appSettings = withBibleTextOutline(GLYPH_STROKE))
    }

    @Test
    fun `lyrics with an outline on their glyphs`() = shoot("song_lyrics_outline") {
        SongPresenter(
            lyricSection = song(),
            appSettings = AppSettings(
                songSettings = SongSettings(
                    outlines = SongSettings().outlines.copy(lyrics = GLYPH_STROKE),
                ),
            ),
        )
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

    // ── Bible ───────────────────────────────────────────────────────────────────────────────────

    @Test
    fun `a verse of scripture`() =
        shoot("bible") { BiblePresenter(selectedVerses = listOf(verse()), appSettings = bibleSettings()) }

    /** A range is one entry carrying the whole passage — the list is one entry per *translation*. */
    @Test
    fun `a range of verses`() = shoot("bible_range") {
        BiblePresenter(
            selectedVerses = listOf(
                verse(
                    text = "For God so loved the world, that he gave his only begotten Son, that " +
                        "whosoever believeth in him should not perish, but have everlasting life. " +
                        "For God sent not his Son into the world to condemn the world.",
                    range = "16-17",
                ),
            ),
            appSettings = bibleSettings(),
        )
    }

    @Test
    fun `a long passage`() =
        shoot("bible_long") {
            BiblePresenter(
                selectedVerses = listOf(verse(text = LONG_PASSAGE)),
                appSettings = bibleSettings(),
            )
        }

    @Test
    fun `two translations`() = shoot("bible_two_translations") {
        BiblePresenter(selectedVerses = listOf(verse(), verseRu()), appSettings = translations(2))
    }

    @Test
    fun `three translations`() = shoot("bible_three_translations") {
        BiblePresenter(
            selectedVerses = listOf(verse(), verseRu(), verseEs()),
            appSettings = translations(3),
        )
    }

    @Test
    fun `three translations with dividers`() = shoot("bible_translations_divided") {
        BiblePresenter(
            selectedVerses = listOf(verse(), verseRu(), verseEs()),
            appSettings = translations(3).let {
                it.copy(bibleSettings = it.bibleSettings.copy(multiTranslationDivider = true))
            },
        )
    }

    @Test
    fun `the reference above the text`() = shoot("bible_reference_above") {
        BiblePresenter(selectedVerses = listOf(verse()), appSettings = bibleSettings(referencePosition = "Above"))
    }

    @Test
    fun `the reference carrying the translation`() = shoot("bible_reference_abbreviation") {
        BiblePresenter(selectedVerses = listOf(verse()), appSettings = bibleSettings(showAbbreviation = true))
    }

    @Test
    fun `styled scripture`() = shoot("bible_styled") {
        BiblePresenter(
            selectedVerses = listOf(verse()),
            appSettings = bibleSettings(
                textColor = "#FFD54F",
                textBold = true,
                textItalic = true,
                textShadow = true,
                referenceColor = "#90CAF9",
            ),
        )
    }

    /** The reference in its own size and colour — it is not the verse and should not read as it. */
    @Test
    fun `a reference set apart from the verse`() = shoot("bible_reference_styled") {
        BiblePresenter(
            selectedVerses = listOf(verse()),
            appSettings = bibleSettings(
                referenceColor = "#FFD54F",
                referenceFontSize = 36,
                referenceBold = true,
            ),
        )
    }

    /** The other way round: a reference larger than the verse, centred over it. */
    @Test
    fun `a reference larger than the verse`() = shoot("bible_reference_large") {
        BiblePresenter(
            selectedVerses = listOf(verse()),
            appSettings = bibleSettings(
                referencePosition = "Above",
                referenceFontSize = 96,
                referenceColor = "#90CAF9",
                referenceHorizontalAlignment = Constants.CENTER,
            ),
        )
    }

    /** A reference at a size the frame cannot hold. */
    @Test
    fun `a reference too large for the frame`() = shoot("bible_reference_overflow") {
        BiblePresenter(
            selectedVerses = listOf(verse()),
            appSettings = bibleSettings(referenceFontSize = 300, referenceColor = "#FFD54F"),
        )
    }

    /** Verse and reference shadowed over a photograph, and the same without, to compare. */
    @Test
    fun `scripture and reference shadowed over a photograph`() = shoot("bible_reference_shadow_on_image") {
        BiblePresenter(
            selectedVerses = listOf(verse()),
            appSettings = bibleSettings(
                textShadow = true,
                referenceShadow = true,
                referenceColor = "#FFD54F",
                referenceFontSize = 40,
            ).copy(backgroundSettings = BackgroundSettings(bibleBackground = imageBackground())),
        )
    }

    @Test
    fun `scripture and reference unshadowed over a photograph`() = shoot("bible_reference_on_image") {
        BiblePresenter(
            selectedVerses = listOf(verse()),
            appSettings = bibleSettings(referenceColor = "#FFD54F", referenceFontSize = 40)
                .copy(backgroundSettings = BackgroundSettings(bibleBackground = imageBackground())),
        )
    }

    @Test
    fun `scripture centred`() = shoot("bible_align_center") {
        BiblePresenter(
            selectedVerses = listOf(verse()),
            appSettings = bibleSettings(textHorizontalAlignment = Constants.CENTER),
        )
    }

    @Test
    fun `scripture on a gradient`() = shoot("bible_background_gradient") {
        BiblePresenter(
            selectedVerses = listOf(verse()),
            appSettings = bibleBackground(
                BackgroundConfig(
                    backgroundType = Constants.BACKGROUND_GRADIENT,
                    backgroundColor = "#10131A",
                    gradientEnabled = true,
                    gradientTopColor = "#2B3A67",
                    gradientTopOpacity = 0.9f,
                    gradientBottomColor = "#000000",
                    gradientBottomOpacity = 0.9f,
                ),
            ),
        )
    }

    @Test
    fun `scripture on a photograph`() = shoot("bible_background_image") {
        BiblePresenter(
            selectedVerses = listOf(verse()),
            appSettings = bibleBackground(
                BackgroundConfig(backgroundType = Constants.BACKGROUND_IMAGE, backgroundImage = photo().absolutePath),
            ),
        )
    }

    @Test
    fun `scripture on the normal output, for comparison`() = shoot("bible_normal_coloured") {
        BiblePresenter(selectedVerses = listOf(verse()), appSettings = colouredBible())
    }

    @Test
    fun `scripture with the background suppressed`() = shoot("bible_no_background") {
        BiblePresenter(selectedVerses = listOf(verse()), appSettings = colouredBible(), showBackground = false)
    }

    @Test
    fun `the scripture key signal`() = shoot("bible_key") {
        BiblePresenter(
            selectedVerses = listOf(verse()),
            appSettings = colouredBible(),
            outputRole = Constants.OUTPUT_ROLE_KEY,
        )
    }

    @Test
    fun `scripture mid-crossfade`() = shoot("bible_crossfade") {
        BiblePresenter(selectedVerses = listOf(verse()), appSettings = bibleSettings(), transitionAlpha = 0.4f)
    }

    // ── Announcements ───────────────────────────────────────────────────────────────────────────

    @Test
    fun `an announcement`() = shoot("announcement") {
        AnnouncementsPresenter(text = NOTICE, appSettings = announcementSettings())
    }

    @Test
    fun `an announcement in a corner`() = shoot("announcement_corner") {
        AnnouncementsPresenter(
            text = NOTICE,
            appSettings = announcementSettings(position = Constants.TOP_LEFT),
        )
    }

    @Test
    fun `a styled announcement on a plate`() = shoot("announcement_styled") {
        AnnouncementsPresenter(
            text = NOTICE,
            appSettings = announcementSettings(
                textColor = "#FFD54F",
                backgroundColor = "#1B2A5B",
                fontSize = 96,
                bold = true,
            ),
        )
    }

    @Test
    fun `a countdown on screen`() = shoot("announcement_timer") {
        AnnouncementsPresenter(text = "05:00", appSettings = announcementSettings(fontSize = 200))
    }

    // Not shot: an announcement with the background suppressed. The announcement's own plate is
    // drawn either way and its ground is transparent by default, so it renders as `announcement` does.

    // ── Pictures ────────────────────────────────────────────────────────────────────────────────

    @Test
    fun `a photograph`() = shoot("picture") { PicturePresenter(imagePath = photo().absolutePath) }

    /** Half way through a crossfade from one photograph to the next. */
    @Test
    fun `a picture mid-crossfade`() = shoot("picture_crossfade") {
        PicturePresenter(
            imagePath = photo().absolutePath,
            previousImagePath = secondPhoto().absolutePath,
            transitionAlpha = 0.5f,
        )
    }

    @Test
    fun `a picture mid-slide`() = shoot("picture_sliding") {
        PicturePresenter(
            imagePath = photo().absolutePath,
            previousImagePath = secondPhoto().absolutePath,
            slideOffset = 0.4f,
            animationType = AnimationType.SLIDE_LEFT,
        )
    }

    @Test
    fun `no picture to show`() = shoot("picture_none") { PicturePresenter(imagePath = null) }

    // ── Presentation slides ─────────────────────────────────────────────────────────────────────

    @Test
    fun `a slide`() = shoot("presentation_slide") {
        PresentationPresenter(frame = null, slide = slideBitmap())
    }

    @Test
    fun `a slide mid-crossfade`() = shoot("presentation_crossfade") {
        PresentationPresenter(frame = null, slide = slideBitmap(), transitionAlpha = 0.45f)
    }

    /** Frozen: the output holds black rather than showing the deck mid-move. */
    @Test
    fun `a frozen deck`() = shoot("presentation_frozen") {
        PresentationPresenter(frame = null, slide = slideBitmap(), frozen = true)
    }

    // ── Questions ───────────────────────────────────────────────────────────────────────────────

    @Test
    fun `a question`() = shoot("qa_question") { QAPresenter(question = question()) }

    @Test
    fun `a styled question`() = shoot("qa_question_styled") {
        QAPresenter(
            question = question(),
            qaSettings = QASettings(
                textColor = "#FFD54F",
                backgroundColor = "#1B2A5B",
                fontSize = 72,
                bold = true,
                position = Constants.CENTER,
            ),
        )
    }

    @Test
    fun `a long question`() = shoot("qa_question_long") {
        QAPresenter(question = question(LONG_QUESTION))
    }

    // ── Dictionary ──────────────────────────────────────────────────────────────────────────────

    @Test
    fun `a Strong's entry`() = shoot("dictionary_entry") {
        DictionaryPresenter(entry = strongs(), dictionarySettings = DictionarySettings())
    }

    @Test
    fun `a styled Strong's entry`() = shoot("dictionary_entry_styled") {
        DictionaryPresenter(
            entry = strongs(),
            dictionarySettings = DictionarySettings(
                wordColor = "#FFD54F",
                wordFontSize = 140,
                wordBold = true,
                referenceColor = "#90CAF9",
                definitionColor = "#FFFFFF",
            ),
        )
    }

    // ── Canvas scenes ───────────────────────────────────────────────────────────────────────────

    @Test
    fun `a canvas scene`() = shoot("scene") { ScenePresenter(scene = scene()) }

    // ── Extra coverage beyond the landscape suite: these presenters have no full-screen state in
    // PresenterFullScreenScreenshotTest at all (STT and the Lottie band have their own non-screenshot
    // render tests; the QR code has none), so there is no landscape counterpart to mirror -- kept
    // here rather than dropped, since the portrait shape is exactly where a QR code's aspect or a
    // caption band's width is worth a look.

    @Test
    fun `live captions`() = shoot("stt") {
        STTPresenter(
            segments = listOf(sttSegment("Amazing grace how sweet the sound")),
            inProgressText = "",
            translationSegments = emptyList(),
            inProgressTranslation = "",
            highlightedWords = emptyList(),
            sttSettings = STTSettings(dripFeedEnabled = false),
        )
    }

    @Test
    fun `a QR code`() = shoot("qa_qrcode") {
        QAQRCodePresenter(url = "https://example.churchpresenter.org/ask", qaSettings = QASettings())
    }

    @Test
    fun `an animated lower third`() = shoot("lower_third") {
        LowerThirdPresenter(composition = lottieComposition(), progress = { 0.5f }, frame = solidFrame().imageBitmap)
    }

    // ── Fixtures ────────────────────────────────────────────────────────────────────────────────

    private fun song(
        header: String = "[Verse 1]",
        type: String = Constants.SECTION_TYPE_VERSE,
        lines: List<String> = VERSE_LINES,
        secondary: List<String> = emptyList(),
        chords: List<String> = emptyList(),
    ) = LyricSection(
        header = header,
        title = "Amazing Grace",
        songNumber = 42,
        type = type,
        lines = lines,
        translations = if (secondary.isEmpty()) emptyList() else listOf(SectionTranslation(lines = secondary)),
        chordLines = chords,
    )

    private fun songSettings(
        titleDisplay: String = SongSettings().titleDisplay,
        titlePosition: String = SongSettings().titlePosition,
        showNumber: String = SongSettings().showNumber,
        fullscreenLanguageDisplay: String = SongSettings().fullscreenLanguageDisplay,
        bilingualLayout: String = SongSettings().bilingualLayout,
        lyricsColor: String = SongSettings().lyricsColor,
        lyricsChordColor: String = SongSettings().lyricsChordColor,
        lyricsBold: Boolean = false,
        lyricsItalic: Boolean = false,
        lyricsUnderline: Boolean = false,
        lyricsShadow: Boolean = false,
        lyricsAlignment: String = SongSettings().lyricsAlignment,
        fullscreenDisplayMode: String = SongSettings().fullscreenDisplayMode,
        lyricsHorizontalAlignment: String = SongSettings().lyricsHorizontalAlignment,
        lyricsFontSize: Int = SongSettings().lyricsFontSize,
        lyricsFontSizeAutoFit: Boolean = true,
        lyricsMaxFontSize: Int = SongSettings().lyricsMaxFontSize,
        lyricsShadowColor: String = SongSettings().lyricsShadowColor,
        lyricsShadowSize: Int = SongSettings().lyricsShadowSize,
        lyricsShadowOpacity: Int = SongSettings().lyricsShadowOpacity,
        titleSlideEnabled: Boolean = false,
        titleFontSize: Int = SongSettings().titleFontSize,
        titleColor: String = SongSettings().titleColor,
        titleBold: Boolean = false,
        songNumberFontSize: Int = SongSettings().songNumberFontSize,
        songNumberColor: String = SongSettings().songNumberColor,
        songNumberBold: Boolean = false,
        songNumberPosition: String = SongSettings().songNumberPosition,
        songNumberCorner: String = SongSettings().songNumberCorner,
        songNumberHorizontalAlignment: String = SongSettings().songNumberHorizontalAlignment,
        songNumberShadow: Boolean = false,
        titleShadow: Boolean = false,
        marginTop: Int = SongSettings().marginTop,
        marginBottom: Int = SongSettings().marginBottom,
        marginLeft: Int = SongSettings().marginLeft,
        marginRight: Int = SongSettings().marginRight,
    ) = AppSettings(
        songSettings = SongSettings(
            titleDisplay = titleDisplay,
            titlePosition = titlePosition,
            showNumber = showNumber,
            fullscreenLanguageDisplay = fullscreenLanguageDisplay,
            bilingualLayout = bilingualLayout,
            lyricsColor = lyricsColor,
            lyricsChordColor = lyricsChordColor,
            lyricsBold = lyricsBold,
            lyricsItalic = lyricsItalic,
            lyricsUnderline = lyricsUnderline,
            lyricsShadow = lyricsShadow,
            lyricsAlignment = lyricsAlignment,
            fullscreenDisplayMode = fullscreenDisplayMode,
            lyricsHorizontalAlignment = lyricsHorizontalAlignment,
            lyricsFontSize = lyricsFontSize,
            lyricsFontSizeAutoFit = lyricsFontSizeAutoFit,
            lyricsMaxFontSize = lyricsMaxFontSize,
            lyricsShadowColor = lyricsShadowColor,
            lyricsShadowSize = lyricsShadowSize,
            lyricsShadowOpacity = lyricsShadowOpacity,
            titleSlideEnabled = titleSlideEnabled,
            titleFontSize = titleFontSize,
            titleColor = titleColor,
            titleBold = titleBold,
            songNumberFontSize = songNumberFontSize,
            songNumberColor = songNumberColor,
            songNumberBold = songNumberBold,
            songNumberPosition = songNumberPosition,
            songNumberCorner = songNumberCorner,
            songNumberHorizontalAlignment = songNumberHorizontalAlignment,
            songNumberShadow = songNumberShadow,
            titleShadow = titleShadow,
            marginTop = marginTop,
            marginBottom = marginBottom,
            marginLeft = marginLeft,
            marginRight = marginRight,
        ),
    )

    /** Amber words on a navy ground, so the three output roles are told apart. */
    private fun colouredSong() = AppSettings(
        songSettings = SongSettings(lyricsColor = "#FFD54F"),
        backgroundSettings = BackgroundSettings(songBackground = BackgroundConfig(backgroundColor = "#3B1F5B")),
    )

    private fun songBackground(config: BackgroundConfig) =
        AppSettings(backgroundSettings = BackgroundSettings(songBackground = config))

    /** Amber scripture on a purple ground, so the output roles are told apart. */
    private fun colouredBible() = bibleSettings(textColor = "#FFD54F", referenceColor = "#FFD54F").copy(
        backgroundSettings = BackgroundSettings(bibleBackground = BackgroundConfig(backgroundColor = "#3B1F5B")),
    )

    private fun bibleBackground(config: BackgroundConfig) = bibleSettings().copy(
        backgroundSettings = BackgroundSettings(bibleBackground = config),
    )

    /**
     * The full-screen scripture profile.
     *
     * `BibleSettings` carries a `primary*` set for the navigation bible and a `lowerThird*` set
     * beside it; these are the former, which is what a full-screen shot is of.
     */
    private fun bibleSettings(
        textColor: String = BibleSettings().primaryBibleColor,
        textBold: Boolean = false,
        textItalic: Boolean = false,
        textShadow: Boolean = false,
        textHorizontalAlignment: String = BibleSettings().primaryBibleHorizontalAlignment,
        referenceColor: String = BibleSettings().primaryReferenceColor,
        referencePosition: String = BibleSettings().primaryReferencePosition,
        showAbbreviation: Boolean = false,
        textFontSize: Int = BibleSettings().primaryBibleFontSize,
        referenceFontSize: Int = BibleSettings().primaryReferenceFontSize,
        referenceBold: Boolean = false,
        referenceShadow: Boolean = false,
        referenceHorizontalAlignment: String = BibleSettings().primaryReferenceHorizontalAlignment,
    ) = AppSettings(
        bibleSettings = BibleSettings(
            // Without this the translation list is empty, no entry matches the verse's own
            // `translationFileName`, and every setting below is silently ignored.
            primaryBible = KJV,
            primaryBibleColor = textColor,
            primaryBibleBold = textBold,
            primaryBibleItalic = textItalic,
            primaryBibleShadow = textShadow,
            primaryBibleFontSize = textFontSize,
            primaryBibleHorizontalAlignment = textHorizontalAlignment,
            primaryReferenceColor = referenceColor,
            primaryReferenceFontSize = referenceFontSize,
            primaryReferenceBold = referenceBold,
            primaryReferenceShadow = referenceShadow,
            primaryReferenceHorizontalAlignment = referenceHorizontalAlignment,
            primaryReferencePosition = referencePosition,
            primaryShowAbbreviation = showAbbreviation,
        ),
    )

    /** [count] translations configured, which is what puts the presenter in multi-translation mode. */
    private fun translations(count: Int) = AppSettings(
        bibleSettings = BibleSettings(
            translations = TRANSLATION_FILES.take(count).map { BibleTranslationSettings(fileName = it) },
        ),
    )

    /** The Bible stack with [backdrop] behind each of [count] translations' verse text. */
    private fun withBibleTextBackdrop(backdrop: TextBackdrop, count: Int = 1) = AppSettings(
        bibleSettings = BibleSettings(primaryBible = KJV).withTranslations(
            listOf(KJV, "rst.spb").take(count).map {
                BibleTranslationSettings(fileName = it, textBackdrop = backdrop)
            },
        ),
    )

    /** The same, for the stroke around the verse's glyphs. */
    private fun withBibleTextOutline(outline: TextOutline) = AppSettings(
        bibleSettings = BibleSettings(primaryBible = KJV).withTranslations(
            listOf(BibleTranslationSettings(fileName = KJV, textOutline = outline)),
        ),
    )

    private fun verse(
        number: Int = 16,
        text: String = "For God so loved the world, that he gave his only begotten Son.",
        fileName: String = KJV,
        abbreviation: String = "KJV",
        range: String = "",
    ) = SelectedVerse(
        translationFileName = fileName,
        bibleAbbreviation = abbreviation,
        bibleName = abbreviation,
        bookName = "John",
        chapter = 3,
        verseNumber = number,
        verseText = text,
        verseRange = range,
    )

    private fun verseRu() = verse(
        text = "Ибо так возлюбил Бог мир, что отдал Сына Своего Единородного.",
        fileName = "rst.spb",
        abbreviation = "RST",
    )

    private fun verseEs() = verse(
        text = "Porque de tal manera amó Dios al mundo, que ha dado a su Hijo unigénito.",
        fileName = "rvr.spb",
        abbreviation = "RVR",
    )

    private fun announcementSettings(
        textColor: String = AnnouncementsSettings().textColor,
        backgroundColor: String = AnnouncementsSettings().backgroundColor,
        fontSize: Int = AnnouncementsSettings().fontSize,
        bold: Boolean = false,
        position: String = AnnouncementsSettings().position,
    ) = AppSettings(
        announcementsSettings = AnnouncementsSettings(
            text = NOTICE,
            textColor = textColor,
            backgroundColor = backgroundColor,
            fontSize = fontSize,
            bold = bold,
            position = position,
            // The shipped default slides the text in over twelve seconds, so a capture of it is an
            // empty frame — the same reason the Announcements *tab* shots pin this off.
            animationType = Constants.ANIMATION_NONE,
        ),
    )

    private fun question(text: String = "How do I join a small group?") =
        Question(id = "q1", text = text, timestamp = 0L, status = QuestionStatus.APPROVED)

    private fun strongs() = StrongsEntry(
        number = "G26",
        word = "ἀγάπη",
        transliteration = "agape",
        pronunciation = "ag-ah'-pay",
        definition = "brotherly love, affection, benevolence",
        kjvUsage = "love, charity",
    )

    private fun scene() = Scene(
        name = "Welcome",
        sources = listOf(
            SceneSource.ColorSource(id = "c1", name = "Backdrop", color = "#1B2A5B"),
            SceneSource.TextSource(
                id = "t1",
                name = "Welcome",
                text = "Welcome to the 10:30 service",
                transform = SourceTransform(x = 0.1f, y = 0.4f, width = 0.8f, height = 0.2f),
                fontSize = 96,
            ),
        ),
    )

    /** A stand-in for a rasterised deck slide, sized for a portrait output. */
    private fun slideBitmap(): ImageBitmap {
        val bitmap = ImageBitmap(1080, 1920)
        val canvas = Canvas(bitmap)
        fun bar(left: Float, top: Float, width: Float, height: Float, colour: ComposeColor) {
            canvas.drawRect(left, top, left + width, top + height, Paint().apply { color = colour })
        }
        bar(0f, 0f, 1080f, 1920f, ComposeColor(0xFFFAFAFA))
        bar(0f, 0f, 1080f, 160f, ComposeColor(0xFF2B3A67))
        bar(80f, 320f, 900f, 80f, ComposeColor(0xFF20242B))
        listOf(480f, 580f, 680f).forEach { y -> bar(80f, y, 900f, 40f, ComposeColor(0xFFC9CDD4)) }
        bar(80f, 820f, 400f, 90f, ComposeColor(0xFF3F7D58))
        return bitmap
    }

    private fun imageBackground() =
        BackgroundConfig(backgroundType = Constants.BACKGROUND_IMAGE, backgroundImage = photo().absolutePath)

    private fun sttSegment(text: String) =
        STTSegment(id = 1, timestamp = "", text = text, start = 0.0, end = 1.0, completed = true)

    private fun lottieComposition() = LottieComposition.Companion.parse(
        """{"v":"5.5.2","fr":30,"ip":0,"op":30,"w":100,"h":100,"nm":"test","ddd":0,"assets":[],"layers":[]}""",
    )

    /** A small solid-colour Lottie frame, since no real animation asset is loaded in this suite. */
    private fun solidFrame(): LottieFrame {
        val size = 4
        val bitmap = Bitmap()
        bitmap.allocN32Pixels(size, size)
        val pixels = IntArray(size * size) { 0xFF2B3A67.toInt() }
        val bytes = ByteArray(pixels.size * 4)
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer().put(pixels)
        bitmap.installPixels(bytes)
        bitmap.setImmutable()
        return LottieFrame(bitmap.asComposeImageBitmap(), 0, bitmap)
    }

    /** A second photograph, so a transition has something to move between. */
    private fun secondPhoto(): File {
        FIXTURES.mkdirs()
        val file = File(FIXTURES, "backdrop2.png")
        val image = BufferedImage(1080, 1920, BufferedImage.TYPE_INT_RGB)
        val canvas = image.createGraphics()
        canvas.paint = GradientPaint(0f, 0f, Color(0x7B3FA6), 0f, 1920f, Color(0xF5A08E))
        canvas.fillRect(0, 0, 1080, 1920)
        canvas.dispose()
        ImageIO.write(image, "png", file)
        return file
    }

    /** A real, decodable image for the image-background states. */
    private fun photo(): File {
        photoRequested = true
        FIXTURES.mkdirs()
        val file = File(FIXTURES, "backdrop.png")
        val image = BufferedImage(1080, 1920, BufferedImage.TYPE_INT_RGB)
        val canvas = image.createGraphics()
        canvas.paint = GradientPaint(0f, 0f, Color(0x2B3A67), 0f, 1920f, Color(0x8FB3F5))
        canvas.fillRect(0, 0, 1080, 1920)
        canvas.color = Color(0x1B2A5B)
        canvas.fillOval(730, 120, 250, 250)
        canvas.dispose()
        ImageIO.write(image, "png", file)
        return file
    }

    private companion object {
        const val SECTION = "presenterPortraitFullScreen"

        const val PHOTO_TIMEOUT_MS = 5_000L
        const val PHOTO_PROBE_STEP = 40
        const val PHOTO_BLUE_MARGIN = 0.1f
        val FIXTURES = File("build/screenshot-fixtures/presenter-portrait")

        val VERSE_LINES = listOf(
            "Amazing grace how sweet the sound",
            "That saved a wretch like me",
        )

        /** A second verse of its own, so a page that is not the first does not look like one. */
        val VERSE_TWO_LINES = listOf(
            "'Twas grace that taught my heart to fear",
            "And grace my fears relieved",
        )

        /** [VERSE_LINES] as the band reads them, chords inline before the syllable they land on. */
        val CHORD_LINES = listOf(
            "[G]Amazing [C]grace how [G]sweet the sound",
            "That [D]saved a [G]wretch like me",
        )

        /** [CHORD_LINES] with a chord-only intro folded in ahead of it, carrying no words. */
        val INTRO_AND_CHORD_LINES = listOf("[Intro]", "[G] [C] [D] [G]") + CHORD_LINES

        val SECONDARY_LINES = listOf(
            "О благодать, спасён тобой",
            "Я из пучины бед",
        )

        val THIRD_LINES = listOf(
            "Grâce infinie, quel doux son",
            "Qui a sauvé un pécheur",
        )

        val FOURTH_LINES = listOf(
            "Oore-ofe, ohun didun yi",
            "Ti gba elese la",
        )

        val LONG_VERSE = listOf(
            "Amazing grace how sweet the sound that saved a wretch like me",
            "I once was lost but now am found, was blind but now I see",
            "'Twas grace that taught my heart to fear, and grace my fears relieved",
            "How precious did that grace appear the hour I first believed",
        )

        const val LONG_TITLE = "Amazing Grace, How Sweet the Sound That Saved a Wretch Like Me"

        const val NOTICE = "Prayer meeting Wednesday at 7pm in the hall"

        const val LONG_QUESTION =
            "How should a small group decide what to study together, and how often should the " +
                "group change what it is reading?"

        const val LONG_PASSAGE =
            "The LORD is my shepherd; I shall not want. He maketh me to lie down in green " +
                "pastures: he leadeth me beside the still waters. He restoreth my soul: he leadeth " +
                "me in the paths of righteousness for his name's sake."

        /** A band behind each line. Not near-black: a dark plate on a dark slide shows nothing. */
        val LINE_PLATE = TextBackdrop(
            lineBackground = true,
            lineBackgroundColor = "#1B3A6B",
            lineBackgroundOpacity = 85,
        )

        /** A box around the block. No fill: with one it stops being a box of its own. */
        val BORDER_BOX = TextBackdrop(
            border = true,
            borderColor = "#FFD54F",
            borderWidth = 6,
            borderPadding = 18,
            borderRadius = 12,
        )

        /** `enabled` defaults to false, and without it `isVisible` is false and nothing is stroked. */
        val GLYPH_STROKE = TextOutline(enabled = true, width = 6, color = "#101820")

        const val KJV = "kjv.spb"

        val TRANSLATION_FILES = listOf(KJV, "rst.spb", "rvr.spb")
    }
}
