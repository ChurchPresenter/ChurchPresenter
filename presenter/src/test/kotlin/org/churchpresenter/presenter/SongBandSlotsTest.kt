package org.churchpresenter.presenter

import androidx.compose.ui.graphics.Color
import org.churchpresenter.core.models.songs.LyricSection
import org.churchpresenter.core.models.songs.SectionTranslation
import org.churchpresenter.settings.SongSettings
import org.churchpresenter.settings.languageDisplayOrder
import org.churchpresenter.settings.songLanguageSelection
import org.churchpresenter.settings.utils.Constants
import kotlin.test.Test
import kotlin.test.assertEquals

class SongBandSlotsTest {

    private companion object {
        const val TEXT_1 = BibleLottieTemplate.LAYER_TEXT_1
        const val TEXT_2 = BibleLottieTemplate.LAYER_TEXT_2
        const val TEXT_3 = BibleLottieTemplate.LAYER_TEXT_3
        const val TEXT_4 = BibleLottieTemplate.LAYER_TEXT_4
        const val REFERENCE_1 = BibleLottieTemplate.LAYER_REFERENCE_1
        const val REFERENCE_2 = BibleLottieTemplate.LAYER_REFERENCE_2
        const val REFERENCE_3 = BibleLottieTemplate.LAYER_REFERENCE_3
        const val REFERENCE_4 = BibleLottieTemplate.LAYER_REFERENCE_4
    }

    private val verse = LyricSection(
        header = "[Verse 1]",
        title = "Amazing Grace",
        songNumber = 12,
        type = "verse",
        lines = listOf("Amazing grace, how sweet the sound", "That saved a wretch like me"),
        translations = listOf(
            SectionTranslation(
                title = "Sublime Gracia",
                lines = listOf("Sublime gracia del Señor", "Que a un pecador salvó"),
            ),
        ),
    )

    /** The same verse in four languages, for the tests past two slots. */
    private val fourLanguageVerse = verse.copy(
        translations = verse.translations + listOf(
            SectionTranslation(title = "Grâce infinie", lines = listOf("Grâce infinie, quel doux son")),
            SectionTranslation(title = "Oore-ofe", lines = listOf("Oore-ofe, ohun didun yi")),
        ),
    )
    private val chorus = verse.copy(header = "[Chorus]", type = Constants.SECTION_TYPE_CHORUS)
    private val lineMode = SongSettings(lowerThirdDisplayMode = Constants.SONG_DISPLAY_MODE_LINE)
    private val verseMode = SongSettings(lowerThirdDisplayMode = Constants.SONG_DISPLAY_MODE_VERSE)

    private fun slots(
        section: LyricSection = verse,
        settings: SongSettings = lineMode,
        language: String = Constants.SONG_LANG_PRIMARY,
        line: Int = 0,
        availableSlots: Int = 1,
        all: List<LyricSection> = listOf(verse, chorus),
        index: Int = 0,
    ) = songBandSlots(
        SongBandPage(section, all, index, line),
        settings,
        // What `SongLook` hands the band: the output's mode -- the lower third's own setting where
        // the output names none -- resolved against this song's languages.
        songLanguageSelection(
            language.ifBlank { settings.lowerThirdLanguageDisplay },
            emptyList(),
            section.translations.size + 1,
            settings.languageDisplayOrder(),
        ),
        availableSlots,
        isKey = false,
    )

    private fun Map<String, BandSlotText>.text(name: String) = getValue(name).text

    @Test
    fun `one line at a time in line mode, the whole section in verse mode`() {
        assertEquals("That saved a wretch like me", slots(line = 1).text(TEXT_1))
        assertEquals(verse.lines.joinToString("\n"), slots(settings = verseMode, line = 1).text(TEXT_1))
        val pastTheEnd = slots(line = 99).text(TEXT_1)
        assertEquals("That saved a wretch like me", pastTheEnd, "a line past the end is the last one")
    }

    @Test
    fun `languages go to the slots the template has`() {
        val both = slots(language = Constants.SONG_LANG_BOTH, availableSlots = 2)
        assertEquals("Amazing grace, how sweet the sound", both.text(TEXT_1))
        assertEquals("Sublime gracia del Señor", both.text(TEXT_2))
        val stacked = slots(language = Constants.SONG_LANG_BOTH, availableSlots = 1)
        assertEquals("Amazing grace, how sweet the sound\nSublime gracia del Señor", stacked.text(TEXT_1))
        assertEquals("", stacked.text(TEXT_2))
        assertEquals("Sublime gracia del Señor", slots(language = Constants.SONG_LANG_SECONDARY).text(TEXT_1))
        val primaryBySetting = lineMode.copy(lowerThirdLanguageDisplay = Constants.SONG_LANG_PRIMARY)
        val fromSetting = slots(language = "", settings = primaryBySetting).text(TEXT_1)
        assertEquals("Amazing grace, how sweet the sound", fromSetting, "no override falls back to the setting")
    }

    @Test
    fun `an alias leads the title as written, with no dot after it`() {
        val settings = lineMode.copy(
            titleLowerThirdDisplay = Constants.FIRST_PAGE,
            showNumberLowerThird = Constants.FIRST_PAGE,
        )
        val aliased = verse.copy(alias = "Ch 12")

        val band = slots(section = aliased, all = listOf(aliased, chorus), settings = settings)
        assertEquals("Ch 12 Amazing Grace", band.text(REFERENCE_1))
    }

    @Test
    fun `the title follows the title display rule and carries the number when it shows`() {
        val firstPage = slots(
            settings = lineMode.copy(
                titleLowerThirdDisplay = Constants.FIRST_PAGE,
                showNumberLowerThird = Constants.FIRST_PAGE,
            ),
        )
        assertEquals("12. Amazing Grace", firstPage.text(REFERENCE_1))
        val onChorus =
            slots(section = chorus, index = 1, settings = lineMode.copy(titleLowerThirdDisplay = Constants.FIRST_PAGE))
        assertEquals("", onChorus.text(REFERENCE_1), "the chorus is not the first page")
        val never = slots(settings = lineMode.copy(titleLowerThirdDisplay = Constants.NONE))
        assertEquals("", never.text(REFERENCE_1))
        val secondTitle = slots(
            language = Constants.SONG_LANG_BOTH,
            availableSlots = 2,
            settings = lineMode.copy(
                titleLowerThirdDisplay = Constants.EVERY_PAGE,
                showNumberLowerThird = Constants.NONE,
            ),
        )
        assertEquals("Amazing Grace", secondTitle.text(REFERENCE_1))
        assertEquals("Sublime Gracia", secondTitle.text(REFERENCE_2))
    }

    @Test
    fun `the title slide lays its titles in the text slots and its credits on the reference lines`() {
        val titleSlide = LyricSection(
            type = Constants.SECTION_TYPE_TITLE_SLIDE,
            title = "Amazing Grace",
            translations = listOf(SectionTranslation(title = "Sublime Gracia")),
            songNumber = 12,
            author = "John Newton",
            composer = "Traditional",
            ccli = "22025",
            bpm = 84,
        )
        val settings = lineMode.copy(titleSlideShowCcli = true, titleSlideShowTempo = true)
        val pages = listOf(titleSlide, verse)
        val both = Constants.SONG_LANG_BOTH
        val two = slots(section = titleSlide, settings = settings, language = both, availableSlots = 2, all = pages)
        assertEquals("12 – Amazing Grace", two.text(TEXT_1))
        assertEquals("Sublime Gracia", two.text(TEXT_2))
        assertEquals("John Newton  ·  Traditional", two.text(REFERENCE_1))
        assertEquals("CCLI #22025  ·  ♩ = 84 BPM", two.text(REFERENCE_2))
        val one = slots(section = titleSlide, settings = settings, language = both, availableSlots = 1, all = pages)
        assertEquals("12 – Amazing Grace\nSublime Gracia", one.text(TEXT_1))
        assertEquals("John Newton  ·  Traditional  ·  CCLI #22025  ·  ♩ = 84 BPM", one.text(REFERENCE_1))
        assertEquals("", one.text(REFERENCE_2))
    }

    @Test
    fun `slots draw with the lower-third typography and the key role goes white`() {
        val settings = SongSettings(
            lyricsLowerThirdColor = "#FF0000",
            lyricsLowerThirdFontSize = 44,
            titleLowerThirdFontType = "Georgia",
            lyricsLowerThirdTransform = Constants.TEXT_TRANSFORM_UPPERCASE,
        )
        val page = SongBandPage(verse, listOf(verse), 0, 0)
        val normal = songBandSlots(page, settings, listOf(0), 1, isKey = false)
        assertEquals(44, normal.getValue(TEXT_1).style.fontSizePt)
        assertEquals("AMAZING GRACE, HOW SWEET THE SOUND", normal.text(TEXT_1))
        assertEquals("Georgia", normal.getValue(REFERENCE_1).style.font.family)
        val key = songBandSlots(page, settings, listOf(0), 1, isKey = true)
        assertEquals(Color.White, key.getValue(TEXT_1).style.color)
    }

    // ── Three and four languages ────────────────────────────────────────────

    @Test
    fun `a four-slot template gets all four languages, one per slot`() {
        val four = slots(
            section = fourLanguageVerse,
            language = Constants.SONG_LANG_BOTH,
            availableSlots = 4,
        )
        assertEquals("Amazing grace, how sweet the sound", four.text(TEXT_1))
        assertEquals("Sublime gracia del Señor", four.text(TEXT_2))
        assertEquals("Grâce infinie, quel doux son", four.text(TEXT_3))
        assertEquals("Oore-ofe, ohun didun yi", four.text(TEXT_4))
    }

    @Test
    fun `a four-language song on a two-slot template shows only the first two, not crammed`() {
        val two = slots(
            section = fourLanguageVerse,
            language = Constants.SONG_LANG_BOTH,
            availableSlots = 2,
        )
        assertEquals("Amazing grace, how sweet the sound", two.text(TEXT_1))
        assertEquals("Sublime gracia del Señor", two.text(TEXT_2))
    }

    @Test
    fun `the third and fourth language modes reach their own language on any template`() {
        assertEquals(
            "Grâce infinie, quel doux son",
            slots(section = fourLanguageVerse, language = Constants.SONG_LANG_THIRD).text(TEXT_1),
        )
        assertEquals(
            "Oore-ofe, ohun didun yi",
            slots(section = fourLanguageVerse, language = Constants.SONG_LANG_FOURTH).text(TEXT_1),
        )
    }

    @Test
    fun `a language the song does not have falls back to the primary`() {
        assertEquals(
            "Amazing grace, how sweet the sound",
            slots(section = verse, language = Constants.SONG_LANG_FOURTH).text(TEXT_1),
            "the verse fixture has no fourth language",
        )
    }

    @Test
    fun `each of the four languages carries its own title once the title is shown`() {
        val settings = lineMode.copy(
            titleLowerThirdDisplay = Constants.EVERY_PAGE,
            showNumberLowerThird = Constants.NONE,
        )
        val four = slots(
            section = fourLanguageVerse,
            language = Constants.SONG_LANG_BOTH,
            availableSlots = 4,
            settings = settings,
        )
        assertEquals("Amazing Grace", four.text(REFERENCE_1))
        assertEquals("Sublime Gracia", four.text(REFERENCE_2))
        assertEquals("Grâce infinie", four.text(REFERENCE_3))
        assertEquals("Oore-ofe", four.text(REFERENCE_4))
    }

    @Test
    fun `slots past the languages a section has are left empty, not stale from a bigger section`() {
        val two = slots(section = verse, language = Constants.SONG_LANG_BOTH, availableSlots = 4)
        assertEquals("", two.text(TEXT_3))
        assertEquals("", two.text(TEXT_4))
    }

    @Test
    fun `with the title hidden no language carries one`() {
        val hidden = slots(
            language = Constants.SONG_LANG_BOTH,
            availableSlots = 2,
            settings = lineMode.copy(titleLowerThirdDisplay = Constants.NONE),
        )
        assertEquals("", hidden.text(REFERENCE_1))
        assertEquals("", hidden.text(REFERENCE_2))
    }

    @Test
    fun `a translation with no title of its own borrows the song's`() {
        val untitled = verse.copy(translations = listOf(verse.translations.single().copy(title = "")))
        val both = slots(
            section = untitled,
            language = Constants.SONG_LANG_BOTH,
            availableSlots = 2,
            settings = lineMode.copy(
                titleLowerThirdDisplay = Constants.EVERY_PAGE,
                showNumberLowerThird = Constants.NONE,
            ),
        )
        assertEquals("Amazing Grace", both.text(REFERENCE_2))
    }

    @Test
    fun `an untranslated line adds nothing to the stacked slot or its own slot`() {
        val untranslated = verse.copy(translations = listOf(verse.translations.single().copy(lines = emptyList())))
        val stacked = slots(section = untranslated, language = Constants.SONG_LANG_BOTH, availableSlots = 1)
        assertEquals("Amazing grace, how sweet the sound", stacked.text(TEXT_1))
        val apart = slots(section = untranslated, language = Constants.SONG_LANG_BOTH, availableSlots = 2)
        assertEquals("", apart.text(TEXT_2))
    }

    @Test
    fun `a section with no lines leaves the lyric slot empty in either mode`() {
        val empty = verse.copy(lines = emptyList(), translations = emptyList())
        assertEquals("", slots(section = empty).text(TEXT_1))
        assertEquals("", slots(section = empty, settings = verseMode).text(TEXT_1))
    }

    @Test
    fun `a title slide with one credit keeps it on the first reference line`() {
        val titleSlide = LyricSection(
            type = Constants.SECTION_TYPE_TITLE_SLIDE,
            title = "Amazing Grace",
            author = "John Newton",
        )
        val two = slots(
            section = titleSlide,
            language = Constants.SONG_LANG_PRIMARY,
            availableSlots = 2,
            all = listOf(titleSlide, verse),
        )
        assertEquals("John Newton", two.text(REFERENCE_1))
        assertEquals("", two.text(REFERENCE_2))
    }

    @Test
    fun `a title slide's credits go only to the reference lines the template has`() {
        val titleSlide = LyricSection(
            type = Constants.SECTION_TYPE_TITLE_SLIDE,
            title = "Amazing Grace",
            author = "John Newton",
            composer = "Traditional",
        )
        // Text1 and Text2 but only Reference1 -- a hand-made file (#1017).
        val page = SongBandPage(titleSlide, listOf(titleSlide, verse), 0, 0)
        val band = songBandSlots(
            page,
            lineMode,
            listOf(0),
            availableSlots = 2,
            isKey = false,
            referenceSlots = 1,
        )
        assertEquals("John Newton  ·  Traditional", band.text(REFERENCE_1))
        assertEquals("", band.text(REFERENCE_2))
    }

    @Test
    fun `a title slide drawn over a whole output takes the full screen's title look`() {
        val title = verse.copy(type = Constants.SECTION_TYPE_TITLE_SLIDE, lines = emptyList())
        val settings = SongSettings(titleFontSize = 90, titleLowerThirdFontSize = 30, titleColor = "#FF0000")
        val page = SongBandPage(title, listOf(title, verse), 0, 0)
        val band = songBandSlots(page, settings, listOf(0), 1, isKey = false)
        val whole = songBandSlots(page, settings, listOf(0), 1, isKey = false, fullScreen = true)

        assertEquals(30, band.getValue(TEXT_1).style.fontSizePt)
        assertEquals(90, whole.getValue(TEXT_1).style.fontSizePt)
        assertEquals(Color.Red, whole.getValue(TEXT_1).style.color)
        assertEquals(band.getValue(TEXT_1).text, whole.getValue(TEXT_1).text, "the words are the same either way")
    }
}
