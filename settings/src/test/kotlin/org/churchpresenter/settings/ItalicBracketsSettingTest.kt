package org.churchpresenter.settings

import kotlinx.serialization.json.Json
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ItalicBracketsSettingTest {

    private val json = Json { ignoreUnknownKeys = true }

    @AfterTest
    fun reset() {
        BracketMarkupFeature.italic = false
    }

    @Test fun `brackets start as written`() {
        assertFalse(json.decodeFromString<BibleSettings>("{}").italicBrackets)
        assertFalse(BracketMarkupFeature.italic)
    }

    @Test fun `the switch belongs to the install, so a save keeps it`() {
        assertTrue("italicBrackets" in BIBLE_GLOBAL_KEYS)
    }

    @Test fun `a profile's styling never replaces the install's switch`() {
        val global = AppSettings(bibleSettings = BibleSettings(italicBrackets = true))
        val profile = OutputProfile(bibleSettings = BibleSettings(italicBrackets = false))

        assertEquals(true, global.resolvedFor(profile).bibleSettings.italicBrackets)
    }
}
