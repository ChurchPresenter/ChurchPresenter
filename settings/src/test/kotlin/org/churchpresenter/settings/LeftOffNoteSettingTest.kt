package org.churchpresenter.settings

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LeftOffNoteSettingTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test fun `the note starts hidden and empty`() {
        val bible = json.decodeFromString<BibleSettings>("{}")
        assertEquals(false, bible.showLeftOffNote)
        assertEquals("", bible.leftOffNote)
    }

    @Test fun `the note and its switch belong to the install, not to a profile`() {
        assertTrue("showLeftOffNote" in BIBLE_GLOBAL_KEYS)
        assertTrue("leftOffNote" in BIBLE_GLOBAL_KEYS)
    }

    @Test fun `a profile's styling never replaces the install's note`() {
        val global = AppSettings(bibleSettings = BibleSettings(showLeftOffNote = true, leftOffNote = "Romans 8:17"))
        val profile = OutputProfile(bibleSettings = BibleSettings(leftOffNote = "other"))

        val resolved = global.resolvedFor(profile).bibleSettings

        assertEquals(true, resolved.showLeftOffNote)
        assertEquals("Romans 8:17", resolved.leftOffNote)
    }
}
