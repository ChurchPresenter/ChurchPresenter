package org.churchpresenter.settings

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The new song settings as they are stored: credits under the title, holy names and the editor choice. */
class SongTitleCreditsSettingsTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
    }

    @Test
    fun `the credits line starts off, in the title's face and the standard size`() {
        val credits = SongTitleCredits()
        assertFalse(credits.showAuthor)
        assertFalse(credits.showComposer)
        assertEquals("", credits.fontType)
        assertEquals(TITLE_CREDITS_FONT_SIZE, credits.fontSize)
    }

    @Test
    fun `holy names start off with the standard list`() {
        val extras = SongLayoutExtras()
        assertFalse(extras.capitalizeHolyNames)
        assertEquals(DEFAULT_HOLY_NAMES, extras.holyNames)
        assertTrue("God" in extras.holyNames && "Jesus" in extras.holyNames)
    }

    @Test
    fun `what the operator sets survives a save and a load`() {
        val set = AppSettings(
            simpleSongEditor = false,
            songSettings = SongSettings(
                layoutExtras = SongLayoutExtras(
                    capitalizeHolyNames = true,
                    holyNames = listOf("God", "Lamb"),
                    titleCredits = SongTitleCredits(
                        showAuthor = true,
                        showComposer = true,
                        fontType = "Serif",
                        fontSize = 30,
                    ),
                ),
            ),
            bibleSettings = BibleSettings(showBiblesList = true),
        )
        val back = json.decodeFromString<AppSettings>(json.encodeToString(set))
        assertEquals(set, back)
    }

    @Test
    fun `settings saved before these existed load with the new ones at their defaults`() {
        val back = json.decodeFromString<AppSettings>("{}")
        assertTrue(back.simpleSongEditor, "the simple editor is the default")
        assertFalse(back.bibleSettings.showBiblesList, "the Bibles list is off")
        assertFalse(back.songSettings.layoutExtras.capitalizeHolyNames)
        assertEquals(SongTitleCredits(), back.songSettings.layoutExtras.titleCredits)
    }
}
