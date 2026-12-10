package org.churchpresenter.settings

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The column layouts and the song title credits as they are saved: what a settings file written
 * before them reads as, and that a layout someone arranged comes back as they left it.
 */
class PanelLayoutSettingsTest {

    @Test
    fun `a settings file from before the layouts opens in the simple style with every panel in its own column`() {
        val settings = settingsJson.decodeFromString(AppSettings.serializer(), "{}")
        assertEquals(PanelLayoutStyle.SIMPLE, settings.panelLayoutStyle)
        assertEquals(PanelLayout(), settings.bibleLayout)
        assertEquals(PanelLayout(), settings.songLayout)
        assertEquals(PanelLayout(), settings.customLayout)
    }

    @Test
    fun `an arranged layout comes back as it was saved`() {
        val arranged = AppSettings(
            panelLayoutStyle = PanelLayoutStyle.DOCKING,
            bibleLayout = PanelLayout(
                columns = listOf(listOf("books", "chapters"), listOf("verses")),
                floating = listOf("bibles"),
                heights = mapOf("books" to 1.4f, "chapters" to 0.6f),
                widths = mapOf("verses" to 1.2f),
            ),
            customLayout = PanelLayout(columns = listOf(listOf("BIBLE"), listOf("SONGS"))),
        )
        val saved = settingsJson.encodeToString(AppSettings.serializer(), arranged)
        val read = settingsJson.decodeFromString(AppSettings.serializer(), saved)
        assertEquals(arranged.panelLayoutStyle, read.panelLayoutStyle)
        assertEquals(arranged.bibleLayout, read.bibleLayout)
        assertEquals(arranged.customLayout, read.customLayout)
    }

    @Test
    fun `title credits start off, in the default face at their default size, and survive a save`() {
        val credits = SongSettings().layoutExtras.titleCredits
        assertEquals(SongTitleCredits(false, false, "", TITLE_CREDITS_FONT_SIZE), credits)

        val chosen = SongLayoutExtras(titleCredits = SongTitleCredits(true, true, "Georgia", 28))
        val read = settingsJson.decodeFromString(
            SongLayoutExtras.serializer(),
            settingsJson.encodeToString(SongLayoutExtras.serializer(), chosen),
        )
        assertEquals(chosen.titleCredits, read.titleCredits)
    }
}
