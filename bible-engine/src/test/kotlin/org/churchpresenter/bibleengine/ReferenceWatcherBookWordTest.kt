package org.churchpresenter.bibleengine

import org.churchpresenter.bibleengine.detection.ReferenceWatcher
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Ordinary and misheard words that look like a book's name. */
class ReferenceWatcherBookWordTest {

    private class TestSticky : ReferenceWatcher.Sticky {
        override var watchBook: Int? = null
        override var watchChapter: Int? = null
        override var watchExpiresAt: Long = 0L
    }

    private fun sticky(book: Int? = null, chapter: Int? = null, expiresAt: Long = 0L) =
        TestSticky().also {
            it.watchBook = book
            it.watchChapter = chapter
            it.watchExpiresAt = expiresAt
        }

    private fun feed(s: TestSticky, utterance: String) = ReferenceWatcher.process(utterance, s, 1_000L)

    private fun run(utterance: String) = feed(TestSticky(), utterance)

    private fun ReferenceWatcher.Ref.triple() = Triple(bookNum, chapter, verseStart)

    @Test fun `an opening verb beside a chapter number is not Revelation`() {
        // GATE: ReferenceWatcher isOrdinaryStemWord — the number corroborated "откр" + ending.
        // TRACE: S14.
        for (verb in listOf("Откройте", "Открой", "открываем", "открыл")) {
            assertNull(sticky().also { feed(it, "$verb 2 главу.") }.watchBook, verb)
        }
    }

    @Test fun `an opening verb keeps the sticky book for the chapter it asks for`() {
        val r = feed(sticky(book = 43, chapter = 1, expiresAt = 100_000L), "Откройте 2 главу, 1 стих.")
        assertEquals(listOf(Triple(43, 2, 1)), r.map { it.triple() })
    }

    @Test fun `an opening verb does not take over the book cited after it`() {
        // GATE: ReferenceWatcher isOrdinaryStemWord. TRACE: S14.
        val r = run("открываем Лук 17 глава 11 стих.")
        assertEquals(listOf(Triple(42, 17, 11)), r.map { it.triple() })
    }

    @Test fun `a count beside a citation does not take over the sticky book`() {
        // GATE: AMBIGUOUS_BOOK_FORMS ("число"). TRACE: S14.
        val s = sticky(book = 66, chapter = 5, expiresAt = 100_000L)
        feed(s, "и число их было велико.")
        assertEquals(66, s.watchBook)
    }

    @Test fun `Numbers spelled as the book still resolves`() {
        assertEquals(listOf(Triple(4, 12, 5)), run("Numbers chapter 12 verse 5.").map { it.triple() })
        assertEquals(listOf(Triple(4, 12, 5)), run("Числа 12 глава 5 стих.").map { it.triple() })
    }

    @Test fun `the misheard Салме is the Psalm, whatever the translation made of it`() {
        // GATE: BookResolver alias — the transcript's book outranks the mistranslated one. TRACE: S14.
        val r = ReferenceWatcher.process("в Салме 15 глава 8 стих.", "in 1 Samuel 15:8.", TestSticky(), 1_000L)
        assertEquals(listOf(Triple(19, 15, 8)), r.map { it.triple() })
    }
}
