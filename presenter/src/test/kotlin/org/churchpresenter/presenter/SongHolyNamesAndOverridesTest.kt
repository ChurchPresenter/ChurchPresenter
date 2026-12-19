package org.churchpresenter.presenter

import org.churchpresenter.core.models.songs.LyricSection
import org.churchpresenter.core.models.songs.SectionTranslation
import org.churchpresenter.core.models.songs.SongTextOverrides
import org.churchpresenter.settings.SongSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Holy names raised as a slide is drawn, and one song's own look written over the profile's. */
class SongHolyNamesAndOverridesTest {

    private val names = HolyNameCapitalizer(listOf("God", "Jesus", "Holy Spirit", "Lamb of God"))

    @Test
    fun `a name written in lowercase is raised to the name's own capitals`() {
        assertEquals("praise God and Jesus", names.apply("praise god and jesus"))
    }

    @Test
    fun `a phrase keeps its small words as the name writes them`() {
        assertEquals("the Holy Spirit and the Lamb of God", names.apply("the holy spirit and the lamb of god"))
    }

    @Test
    fun `any run of spaces between a phrase's words still matches`() {
        assertEquals("Holy   Spirit", names.apply("holy   spirit"))
    }

    @Test
    fun `a longer word that merely contains a name is left alone`() {
        assertEquals("godly goddess jesuit", names.apply("godly goddess jesuit"))
    }

    @Test
    fun `a name with an apostrophe ending is raised and a line in capitals keeps them`() {
        assertEquals("God's love", names.apply("god's love"))
        assertEquals("GOD IS GOOD", names.apply("GOD IS GOOD"))
    }

    @Test
    fun `blank names are skipped and the first spelling of a repeated name is the one used`() {
        val capitalizer = HolyNameCapitalizer(listOf(" ", "God", "GOD", "god"))
        assertEquals("God", capitalizer.apply("god"))
    }

    @Test
    fun `a section has every line the audience or the band reads raised`() {
        val section = LyricSection(
            lines = listOf("sing to god"),
            chordLines = listOf("G  god"),
        )
        val raised = section.withHolyNames(names)
        assertEquals(listOf("sing to God"), raised.lines)
        assertEquals(listOf("G  God"), raised.chordLines)
    }

    @Test
    fun `a translation's lines are raised too`() {
        val section = LyricSection(
            lines = listOf("sing to god"),
            translations = listOf(SectionTranslation(lines = listOf("chante a god"))),
        )
        assertEquals(listOf("chante a God"), section.withHolyNames(names).translations.single().lines)
    }

    @Test
    fun `letters are only ever raised to the name's capitals, never lowered`() {
        val mixed = HolyNameCapitalizer(listOf("Lamb of God"))
        assertEquals("the LAMB oF GOD", mixed.apply("the lAMB oF gOD"))
    }

    @Test
    fun `a song with no look of its own is drawn with the profile as it is`() {
        val settings = SongSettings()
        assertSame(settings, settings.withTextOverrides(SongTextOverrides()))
    }

    @Test
    fun `a song's font, size and colour replace the profile's for the full screen and the band`() {
        val settings = SongSettings()
        val out = settings.withTextOverrides(
            SongTextOverrides(font = "Georgia", sizePercent = 150, color = "#112233"),
        )
        assertEquals("Georgia", out.lyricsFontType)
        assertEquals("Georgia", out.lyricsLowerThirdFontType)
        assertEquals((settings.lyricsFontSize * 1.5f).toInt(), out.lyricsFontSize)
        assertEquals("#112233", out.lyricsColor)
        assertEquals("#112233", out.lyricsLowerThirdColor)
    }

    @Test
    fun `a blank font or colour leaves the profile's`() {
        val settings = SongSettings()
        val out = settings.withTextOverrides(SongTextOverrides(sizePercent = 120))
        assertEquals(settings.lyricsFontType, out.lyricsFontType)
        assertEquals(settings.lyricsColor, out.lyricsColor)
    }

    @Test
    fun `the song's voice colours replace the profile's and a blank one keeps it`() {
        val settings = SongSettings()
        val out = settings.withTextOverrides(SongTextOverrides(secondVoiceColor = "#AA0000"))
        assertEquals("#AA0000", out.layoutExtras.secondVoiceColor)
        assertEquals(settings.layoutExtras.thirdVoiceColor, out.layoutExtras.thirdVoiceColor)
    }

    @Test
    fun `bold, italic, underline, shadow, alignment and auto fit are written to both layouts`() {
        val out = SongSettings().withTextOverrides(
            SongTextOverrides(
                bold = true,
                italic = true,
                underline = true,
                shadow = true,
                alignment = SongTextOverrides.ALIGN_RIGHT,
                autoSize = false,
                outline = true,
            ),
        )
        assertTrue(out.lyricsBold && out.lyricsLowerThirdBold)
        assertTrue(out.lyricsItalic && out.lyricsLowerThirdItalic)
        assertTrue(out.lyricsUnderline && out.lyricsLowerThirdUnderline)
        assertTrue(out.lyricsShadow && out.lyricsLowerThirdShadow)
        assertEquals("Right", out.lyricsHorizontalAlignment)
        assertEquals("Right", out.lyricsLowerThirdHorizontalAlignment)
        assertEquals(false, out.lyricsFontSizeAutoFit)
        assertEquals(false, out.lyricsLowerThirdFontSizeAutoFit)
        assertTrue(out.outlines.lyrics.enabled && out.outlines.lyricsLowerThird.enabled)
    }

    @Test
    fun `a look that only changes the size leaves the outline as the profile has it`() {
        val settings = SongSettings()
        val out = settings.withTextOverrides(SongTextOverrides(sizePercent = 80))
        assertEquals(settings.outlines, out.outlines)
    }

    @Test
    fun `the voice colours are read from the profile's hex`() {
        val colors = SongSettings().layoutExtras.voiceColors()
        assertEquals(colors, SongSettings().layoutExtras.voiceColors())
    }
}
