package org.churchpresenter.presenter

import org.churchpresenter.core.models.bible.SelectedVerse
import org.churchpresenter.settings.BibleTranslationSettings
import org.churchpresenter.settings.utils.Constants
import kotlin.test.Test
import kotlin.test.assertEquals

/** The reference line under a verse: the citation, and where the translation is named. */
class BibleReferenceTextTest {

    private val verse = SelectedVerse(
        bibleAbbreviation = "KJV",
        bibleName = "King James Version",
        bookName = "John",
        chapter = 3,
        verseNumber = 16,
    )

    private fun translation(
        show: Boolean = true,
        style: String = Constants.TRANSLATION_LABEL_BEFORE,
        custom: String = "",
    ) = BibleTranslationSettings(showAbbreviation = show, translationLabelStyle = style, customAbbreviation = custom)

    @Test
    fun `the citation alone when the translation is not asked for`() {
        assertEquals("John 3:16", buildRefText(verse, translation(show = false)))
    }

    @Test
    fun `the abbreviation comes before the citation by default`() {
        assertEquals("KJV John 3:16", buildRefText(verse, translation()))
    }

    @Test
    fun `the abbreviation can follow the citation in brackets`() {
        assertEquals(
            "John 3:16 (KJV)",
            buildRefText(verse, translation(style = Constants.TRANSLATION_LABEL_AFTER_ABBREVIATION)),
        )
    }

    @Test
    fun `the full name can follow the citation in brackets, and falls back to the abbreviation without one`() {
        val after = translation(style = Constants.TRANSLATION_LABEL_AFTER_NAME)
        assertEquals("John 3:16 (King James Version)", buildRefText(verse, after))
        assertEquals("John 3:16 (KJV)", buildRefText(verse.copy(bibleName = "  "), after))
    }

    @Test
    fun `nothing is bracketed when the translation has neither a name nor an abbreviation`() {
        val bare = verse.copy(bibleAbbreviation = "", bibleName = "")
        assertEquals("John 3:16", buildRefText(bare, translation(style = Constants.TRANSLATION_LABEL_AFTER_NAME)))
        assertEquals(
            "John 3:16",
            buildRefText(bare, translation(style = Constants.TRANSLATION_LABEL_AFTER_ABBREVIATION)),
        )
    }

    @Test
    fun `the operator's own abbreviation wins, and a verse range stands in for the number`() {
        val ranged = verse.copy(verseRange = "16-17")
        assertEquals("MINE John 3:16-17", buildRefText(ranged, translation(custom = " MINE ")))
    }

    @Test
    fun `a book with no name leaves the chapter and verse`() {
        assertEquals("3:16", buildRefText(verse.copy(bookName = ""), translation(show = false)))
    }
}
