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
import org.churchpresenter.core.models.bible.SelectedVerse
import org.churchpresenter.core.models.dictionary.StrongsEntry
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
import org.churchpresenter.liveoutput.LottieFrame
import org.churchpresenter.settings.AnnouncementsSettings
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BackgroundConfig
import org.churchpresenter.settings.BackgroundSettings
import org.churchpresenter.settings.BibleSettings
import org.churchpresenter.settings.BibleTranslationSettings
import org.churchpresenter.settings.SongSettings
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.screenshot.PinnedFonts
import org.churchpresenter.sharedui.screenshot.SCREENSHOT_ROOT
import org.churchpresenter.sharedui.screenshot.captureTo
import org.jetbrains.skia.Bitmap
import java.awt.Color
import java.awt.GradientPaint
import java.awt.image.BufferedImage
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.imageio.ImageIO
import androidx.compose.ui.graphics.Color as ComposeColor

/** The portrait output the full-screen states are shot on, and what is put on it. */
abstract class PresenterPortraitFullScreenStage {

    /** A portrait output -- the shape the fix in this change is about. */
    internal val screen = Modifier.size(1080.dp, 1920.dp)

    internal fun shoot(name: String, content: @Composable () -> Unit) =
        runDesktopComposeUiTest(width = 1080, height = 1920) {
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
        translations = if (secondary.isEmpty()) emptyList() else listOf(SectionTranslation(lines = secondary)),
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
    internal fun translations(count: Int) = AppSettings(
        bibleSettings = BibleSettings(
            translations = TRANSLATION_FILES.take(count).map { BibleTranslationSettings(fileName = it) },
        ),
    )

    /** The Bible stack with [backdrop] behind each of [count] translations' verse text. */
    internal fun withBibleTextBackdrop(backdrop: TextBackdrop, count: Int = 1) = AppSettings(
        bibleSettings = BibleSettings(primaryBible = KJV).withTranslations(
            listOf(KJV, "rst.spb").take(count).map {
                BibleTranslationSettings(fileName = it, textBackdrop = backdrop)
            },
        ),
    )

    /** The same, for the stroke around the verse's glyphs. */
    internal fun withBibleTextOutline(outline: TextOutline) = AppSettings(
        bibleSettings = BibleSettings(primaryBible = KJV).withTranslations(
            listOf(BibleTranslationSettings(fileName = KJV, textOutline = outline)),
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

    /** A stand-in for a rasterised deck slide, sized for a portrait output. */
    internal fun slideBitmap(): ImageBitmap {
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

    internal fun imageBackground() =
        BackgroundConfig(backgroundType = Constants.BACKGROUND_IMAGE, backgroundImage = photo().absolutePath)

    internal fun sttSegment(text: String) =
        STTSegment(id = 1, timestamp = "", text = text, start = 0.0, end = 1.0, completed = true)

    internal fun lottieComposition() = LottieComposition.Companion.parse(
        """{"v":"5.5.2","fr":30,"ip":0,"op":30,"w":100,"h":100,"nm":"test","ddd":0,"assets":[],"layers":[]}""",
    )

    /** A small solid-colour Lottie frame, since no real animation asset is loaded in this suite. */
    internal fun solidFrame(): LottieFrame {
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
    internal fun secondPhoto(): File {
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
    internal fun photo(): File {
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

    internal companion object {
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
