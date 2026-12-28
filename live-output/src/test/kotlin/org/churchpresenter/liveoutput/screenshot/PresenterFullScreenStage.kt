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
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.bible.SelectedVerse
import org.churchpresenter.core.models.dictionary.StrongsEntry
import org.churchpresenter.core.models.qa.Question
import org.churchpresenter.core.models.qa.QuestionStatus
import org.churchpresenter.core.models.scene.Scene
import org.churchpresenter.core.models.scene.SceneSource
import org.churchpresenter.core.models.scene.SourceTransform
import org.churchpresenter.core.models.songs.LyricSection
import org.churchpresenter.core.models.songs.SectionTranslation
import org.churchpresenter.core.models.text.TextBackdrop
import org.churchpresenter.core.models.text.TextOutline
import org.churchpresenter.settings.AnnouncementsSettings
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BackgroundConfig
import org.churchpresenter.settings.BackgroundSettings
import org.churchpresenter.settings.BibleSettings
import org.churchpresenter.settings.BibleTranslationSettings
import org.churchpresenter.settings.SongSectionLabel
import org.churchpresenter.settings.SongSettings
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.screenshot.PinnedFonts
import org.churchpresenter.sharedui.screenshot.SCREENSHOT_ROOT
import org.churchpresenter.sharedui.screenshot.captureTo
import java.awt.Color
import java.awt.GradientPaint
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import androidx.compose.ui.graphics.Color as ComposeColor

/** The 1080p output the full-screen states are shot on, and what is put on it. */
abstract class PresenterFullScreenStage {

    /** A 1080p output. */
    internal val screen = Modifier.size(1920.dp, 1080.dp)

    internal fun shoot(name: String, content: @Composable () -> Unit) = runComposeUiTest {
        setContent { PinnedFonts { MaterialTheme { Box(screen) { content() } } } }
        waitForIdle()
        if (photoRequested) awaitPhoto()
        capture(name)
    }

    /** Set by [photo]: the state draws a picture, decoded off the UI thread. */
    internal var photoRequested = false

    /**
     * Waits until the photo is on screen. It decodes on `Dispatchers.IO`, which `waitForIdle` does not
     * wait for, so without this the capture races the decode and can show the black behind it. The
     * photo is the only blue in these states: the text is white and the backdrops grey or black.
     */
    internal fun ComposeUiTest.awaitPhoto() {
        waitUntil(timeoutMillis = PHOTO_TIMEOUT_MS) {
            val pixels = onRoot().captureToImage().toPixelMap()
            (0 until pixels.width step PHOTO_PROBE_STEP).any { x ->
                (0 until pixels.height step PHOTO_PROBE_STEP).any { y ->
                    pixels[x, y].let { it.blue - it.red > PHOTO_BLUE_MARGIN }
                }
            }
        }
    }

    internal fun ComposeUiTest.capture(name: String) {
        captureTo(File("$SCREENSHOT_ROOT/$SECTION/$name.png"))
    }

    // ── Fixtures ────────────────────────────────────────────────────────────────────────────────

    /** The Bible stack with [backdrop] behind the primary's verse text on a full screen. */
    internal fun withBibleTextBackdrop(backdrop: TextBackdrop) = AppSettings(
        bibleSettings = BibleSettings(primaryBible = KJV).withTranslations(
            listOf(BibleTranslationSettings(fileName = KJV, textBackdrop = backdrop)),
        ),
    )

    /** The same, for the stroke around the verse's glyphs. */
    internal fun withBibleTextOutline(outline: TextOutline) = AppSettings(
        bibleSettings = BibleSettings(primaryBible = KJV).withTranslations(
            listOf(BibleTranslationSettings(fileName = KJV, textOutline = outline)),
        ),
    )

    internal fun withSectionLabel(label: SongSectionLabel) = AppSettings(
        songSettings = SongSettings(layoutExtras = SongSettings().layoutExtras.copy(sectionLabel = label)),
    )

    internal fun song(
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
        translations = listOf(SectionTranslation(lines = secondary)),
        chordLines = chords,
    )

    internal fun songSettings(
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
    internal fun colouredSong() = AppSettings(
        songSettings = SongSettings(lyricsColor = "#FFD54F"),
        backgroundSettings = BackgroundSettings(songBackground = BackgroundConfig(backgroundColor = "#3B1F5B")),
    )

    internal fun songBackground(config: BackgroundConfig) =
        AppSettings(backgroundSettings = BackgroundSettings(songBackground = config))

    /** Amber scripture on a purple ground, so the output roles are told apart. */
    internal fun colouredBible() = bibleSettings(textColor = "#FFD54F", referenceColor = "#FFD54F").copy(
        backgroundSettings = BackgroundSettings(bibleBackground = BackgroundConfig(backgroundColor = "#3B1F5B")),
    )

    internal fun bibleBackground(config: BackgroundConfig) = bibleSettings().copy(
        backgroundSettings = BackgroundSettings(bibleBackground = config),
    )

    /**
     * The full-screen scripture profile.
     *
     * `BibleSettings` carries a `primary*` set for the navigation bible and a `lowerThird*` set
     * beside it; these are the former, which is what a full-screen shot is of.
     */
    internal fun bibleSettings(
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
    /**
     * Two translations, each drawing its verse text on [backdrop].
     *
     * On every entry, not just the first: the backdrop is stored per translation, so setting it on
     * one alone is a plate behind one language and nothing behind the other.
     */
    internal fun twoTranslationsWith(backdrop: TextBackdrop) = AppSettings(
        bibleSettings = BibleSettings(
            translations = TRANSLATION_FILES.take(2).map {
                BibleTranslationSettings(fileName = it, textBackdrop = backdrop)
            },
        ),
    )

    internal fun translations(count: Int) = AppSettings(
        bibleSettings = BibleSettings(
            translations = TRANSLATION_FILES.take(count).map { BibleTranslationSettings(fileName = it) },
        ),
    )

    internal fun verse(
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

    internal fun verseRu() = verse(
        text = "Ибо так возлюбил Бог мир, что отдал Сына Своего Единородного.",
        fileName = "rst.spb",
        abbreviation = "RST",
    )

    internal fun verseEs() = verse(
        text = "Porque de tal manera amó Dios al mundo, que ha dado a su Hijo unigénito.",
        fileName = "rvr.spb",
        abbreviation = "RVR",
    )

    internal fun announcementSettings(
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

    internal fun question(text: String = "How do I join a small group?") =
        Question(id = "q1", text = text, timestamp = 0L, status = QuestionStatus.APPROVED)

    internal fun strongs() = StrongsEntry(
        number = "G26",
        word = "ἀγάπη",
        transliteration = "agape",
        pronunciation = "ag-ah'-pay",
        definition = "brotherly love, affection, benevolence",
        kjvUsage = "love, charity",
    )

    internal fun scene() = Scene(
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

    /** A stand-in for a rasterised deck slide. */
    internal fun slideBitmap(): ImageBitmap {
        val bitmap = ImageBitmap(1920, 1080)
        val canvas = Canvas(bitmap)
        fun bar(left: Float, top: Float, width: Float, height: Float, colour: ComposeColor) {
            canvas.drawRect(left, top, left + width, top + height, Paint().apply { color = colour })
        }
        bar(0f, 0f, 1920f, 1080f, ComposeColor(0xFFFAFAFA))
        bar(0f, 0f, 1920f, 160f, ComposeColor(0xFF2B3A67))
        bar(120f, 320f, 1100f, 80f, ComposeColor(0xFF20242B))
        listOf(480f, 580f, 680f).forEach { y -> bar(120f, y, 1400f, 40f, ComposeColor(0xFFC9CDD4)) }
        bar(120f, 820f, 520f, 90f, ComposeColor(0xFF3F7D58))
        return bitmap
    }

    internal fun imageBackground() =
        BackgroundConfig(backgroundType = Constants.BACKGROUND_IMAGE, backgroundImage = photo().absolutePath)

    /** A second photograph, so a transition has something to move between. */
    internal fun secondPhoto(): File {
        FIXTURES.mkdirs()
        val file = File(FIXTURES, "backdrop2.png")
        val image = BufferedImage(1920, 1080, BufferedImage.TYPE_INT_RGB)
        val canvas = image.createGraphics()
        canvas.paint = GradientPaint(0f, 0f, Color(0x7B3FA6), 1920f, 1080f, Color(0xF5A08E))
        canvas.fillRect(0, 0, 1920, 1080)
        canvas.dispose()
        ImageIO.write(image, "png", file)
        return file
    }

    /** A real, decodable image for the image-background states. */
    internal fun photo(): File {
        photoRequested = true
        FIXTURES.mkdirs()
        val file = File(FIXTURES, "backdrop.png")
        val image = BufferedImage(1920, 1080, BufferedImage.TYPE_INT_RGB)
        val canvas = image.createGraphics()
        canvas.paint = GradientPaint(0f, 0f, Color(0x2B3A67), 1920f, 1080f, Color(0x8FB3F5))
        canvas.fillRect(0, 0, 1920, 1080)
        canvas.color = Color(0x1B2A5B)
        canvas.fillOval(1300, 120, 420, 420)
        canvas.dispose()
        ImageIO.write(image, "png", file)
        return file
    }

    internal companion object {
        const val SECTION = "presenterFullScreen"

        const val PHOTO_TIMEOUT_MS = 5_000L
        const val PHOTO_PROBE_STEP = 40
        const val PHOTO_BLUE_MARGIN = 0.1f
        val FIXTURES = File("build/screenshot-fixtures/presenter")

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

        /** A band behind each line, hugging the text. */
/** Three lines, no two the same width — what "one width for every line" has to be judged on. */
        val RAGGED_LINES = listOf(
            "Amazing grace how sweet the sound",
            "That saved",
            "a wretch like me",
        )

        val LINE_PLATE = TextBackdrop(
            lineBackground = true,
            lineBackgroundColor = "#1B3A6B",
            lineBackgroundOpacity = 85,
        )

        /** A box around the block. Deliberately no fill: with one it stops being a box of its own. */
        val BORDER_BOX = TextBackdrop(
            border = true,
            borderColor = "#FFD54F",
            borderWidth = 6,
            borderPadding = 18,
            borderRadius = 12,
        )

        const val KJV = "kjv.spb"

        val TRANSLATION_FILES = listOf(KJV, "rst.spb", "rvr.spb")
    }
}
