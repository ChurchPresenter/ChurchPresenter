@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.liveoutput.screenshot

import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Canvas
import org.churchpresenter.announcements.presenter.AnnouncementsPresenter
import org.churchpresenter.canvas.ScenePresenter
import org.churchpresenter.core.models.presentation.AnimationType
import org.churchpresenter.dictionary.presenter.DictionaryPresenter
import org.churchpresenter.lowerthird.presenter.LowerThirdPresenter
import org.churchpresenter.presenter.BiblePresenter
import org.churchpresenter.qa.presenter.QAPresenter
import org.churchpresenter.qa.presenter.QAQRCodePresenter
import org.churchpresenter.settings.BackgroundConfig
import org.churchpresenter.settings.BackgroundSettings
import org.churchpresenter.settings.DictionarySettings
import org.churchpresenter.settings.QASettings
import org.churchpresenter.settings.STTSettings
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.slides.presenter.PicturePresenter
import org.churchpresenter.slides.presenter.PresentationPresenter
import org.churchpresenter.stt.presenter.STTPresenter
import kotlin.test.Test

/** The portrait full-screen states beside the songs: scripture, announcements, pictures, slides and captions. */
class PresenterPortraitFullScreenContentScreenshotTest : PresenterPortraitFullScreenStage() {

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
}
