package org.churchpresenter.bibletab

import org.churchpresenter.core.models.bible.SelectedVerse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VersePagesTest {

    private fun words(count: Int) = List(count) { "word$it" }.joinToString(" ")

    @Test
    fun `a verse within the limit is one page`() {
        assertEquals(1, versePageCount(words(45), 45))
    }

    @Test
    fun `a verse past the limit takes as many pages as keep each within it`() {
        assertEquals(2, versePageCount(words(46), 45))
        assertEquals(2, versePageCount(words(90), 45))
        assertEquals(3, versePageCount(words(91), 45))
        assertEquals(6, versePageCount(words(60), 10))
    }

    @Test
    fun `a threshold below the range is held at its floor`() {
        assertEquals(1, versePageCount("Jesus wept.", 0))
        assertEquals(2, versePageCount(words(11), 0))
    }

    @Test
    fun `the pages put back together are the whole verse`() {
        val text = words(70)
        val pages = splitIntoPages(text, 4)

        assertEquals(4, pages.size)
        assertEquals(text, pages.joinToString(" "))
        assertTrue(pages.none { it.isBlank() })
    }

    @Test
    fun `pages come out about equal in length`() {
        val pages = splitIntoPages(words(90), 3)
        val lengths = pages.map { it.length }

        assertTrue(lengths.max() - lengths.min() < 20, "lengths were $lengths")
    }

    @Test
    fun `two pages break at the word nearest the middle`() {
        assertEquals(listOf("one two", "three four"), splitIntoPages("one two three four", 2))
    }

    @Test
    fun `a text with too few words leaves the last pages empty`() {
        assertEquals(listOf("Alleluia", "", ""), splitIntoPages("Alleluia", 3))
        assertEquals(listOf("one", "two", ""), splitIntoPages("one two", 3))
    }

    @Test
    fun `a parallel translation pages along with the primary`() {
        val verses = listOf(
            SelectedVerse(bibleName = "A", bookName = "B", chapter = 1, verseNumber = 1, verseText = words(60)),
            SelectedVerse(bibleName = "C", bookName = "B", chapter = 1, verseNumber = 1, verseText = "short text here"),
        )

        val last = verses.versePage(2, enabled = true, wordThreshold = 20)

        assertEquals(splitIntoPages(words(60), 3)[2], last[0].verseText)
        assertEquals("here", last[1].verseText)
    }

    @Test
    fun `a page past the last shows the last`() {
        val verse = listOf(
            SelectedVerse(bibleName = "A", bookName = "B", chapter = 1, verseNumber = 1, verseText = words(30)),
        )

        val shown = verse.versePage(9, enabled = true, wordThreshold = 10)

        assertEquals(splitIntoPages(words(30), 3)[2], shown[0].verseText)
    }
}
