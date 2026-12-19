package org.churchpresenter.bibleengine

import org.churchpresenter.bibleengine.detection.ReferenceWatcher
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Words spoken in sermons that share a book's name, found by replaying recorded services against what
 * the operator actually put on screen. Each case pairs the ordinary use, which must leave the book
 * being read alone, with the citation in the same shape, which must still resolve.
 */
class ReferenceWatcherServiceWordsTest {

    private class TestSticky : ReferenceWatcher.Sticky {
        override var watchBook: Int? = null
        override var watchChapter: Int? = null
        override var watchExpiresAt: Long = 0L
    }

    private fun reading(book: Int, chapter: Int) =
        TestSticky().also {
            it.watchBook = book
            it.watchChapter = chapter
            it.watchExpiresAt = 100_000L
        }

    private fun feed(s: TestSticky, utterance: String) = ReferenceWatcher.process(utterance, s, 1_000L)

    private fun run(utterance: String) = feed(TestSticky(), utterance).map { it.triple() }

    private fun ReferenceWatcher.Ref.triple() = Triple(bookNum, chapter, verseStart)

    /** Feeds [utterances] while [book] [chapter] is being read, and returns the book still held. */
    private fun bookAfter(book: Int, chapter: Int, vararg utterances: String): Int? {
        val s = reading(book, chapter)
        utterances.forEach { feed(s, it) }
        return s.watchBook
    }

    // ── «исход» — "outcome" ─────────────────────────────────────────────────────

    @Test fun `an outcome is not Exodus`() {
        // TRACE: 2026-12-09, Philippians 2 → Exodus 1:12, 1:15, 1:18.
        val s = reading(50, 2)
        feed(s, "Павел понимал, что его могло ожидать именно такой исход.")
        val refs = feed(s, "Об этом он говорит в первой главе. Это 12 стих.")
        assertEquals(50, s.watchBook)
        assertTrue(refs.none { it.bookNum == 2 }, "$refs")
    }

    @Test fun `every form of the outcome word stays prose`() {
        for (word in listOf("исход", "исхода", "исходе", "исходом", "исходит", "исходя")) {
            assertEquals(50, bookAfter(50, 2, "это $word нашей жизни"), word)
        }
    }

    @Test fun `Exodus cited with its numbers still resolves`() {
        assertEquals(listOf(Triple(2, 20, 3)), run("Исход 20 глава 3 стих."))
        assertEquals(listOf(Triple(2, 3, 5)), run("Книга Исход, 3 глава, 5 стих."))
        assertEquals(listOf(Triple(2, 14, 13)), run("Исход, 14 глава, 13 стих."))
    }

    // ── «при» — "at" — after a finished citation ────────────────────────────────

    @Test fun `the word after a full citation does not take its numbers`() {
        // TRACE: 2026-12-09, 2 Timothy 4:16 → Proverbs 4:16.
        val s = reading(55, 1)
        val refs = feed(s, "И в этом же послании 4 глава 16 стиха При первом моем ответе никого не было.")
        assertEquals(listOf(Triple(55, 4, 16)), refs.map { it.triple() })
        assertEquals(55, s.watchBook)
    }

    @Test fun `a book named after its chapter keyword still takes the number`() {
        val s = TestSticky()
        feed(s, "в 3 главе Бытие")
        assertEquals(1, s.watchBook)
    }

    // ── a lone number before «стих» is the verse ────────────────────────────────

    @Test fun `a prophet quoted in verse 4 is not chapter 4`() {
        // TRACE: 2026-11-01, Isaiah 4:4 shown as a tier-1 citation.
        val refs = ReferenceWatcher.process(
            "И как мы прочитали, пророк Исаия также в 4 стихе говорит такие слова.",
            "And as we read, the prophet Isaiah also says such words in verse 4.",
            reading(46, 11),
            1_000L,
        )
        assertTrue(refs.isEmpty(), "$refs")
    }

    @Test fun `verse 4 of the chapter being read still resolves`() {
        assertEquals(listOf(Triple(23, 53, 4)), feed(reading(23, 53), "Исаия в 4 стихе говорит.").map { it.triple() })
    }

    @Test fun `a chapter followed by its verse keyword still resolves`() {
        assertEquals(listOf(Triple(19, 23, 1)), run("Псалом 23, стих 1."))
        assertEquals(listOf(Triple(19, 10, 13)), run("Psalm 10, verse 13."))
        assertEquals(listOf(Triple(19, 23, 1)), run("Псалом 23, 1 стих."))
    }

    // ── «притча» — "parable" ────────────────────────────────────────────────────

    @Test fun `a parable is not Proverbs`() {
        // TRACE: 2026-07-19, Proverbs 11:24 shown as a tier-1 citation.
        for (word in listOf("притча", "притчу", "притче", "притчею")) {
            assertTrue(run("Однажды Он рассказал $word, 11 глава 24 стих.").none { it.first == 20 }, word)
        }
        assertEquals(42, bookAfter(42, 15, "вспоминается притча о хозяине"))
    }

    @Test fun `притом is not Proverbs`() {
        assertEquals(42, bookAfter(42, 15, "и притом Христос дал такое обещание, 3 стих"))
    }

    @Test fun `Proverbs cited with its numbers still resolves`() {
        assertEquals(listOf(Triple(20, 3, 5)), run("Притчи 3:5."))
        assertEquals(listOf(Triple(20, 16, 9)), run("В книге Притчей, 16 глава 9 стих."))
        assertEquals(listOf(Triple(20, 4, 23)), run("В Притчах 4 глава 23 стих."))
    }

    // ── Jacob ───────────────────────────────────────────────────────────────────

    @Test fun `Jacob the patriarch is not the letter of James`() {
        // TRACE: 2026-11-15, 2026-11-29, 2026-12-06 — book switches to James the operator never showed.
        assertEquals(58, bookAfter(58, 11, "и жил в шатрах с Исааком и Иаковом"))
        assertEquals(58, bookAfter(58, 11, "жил в шатрах с Исааком, Яковом"))
        assertEquals(48, bookAfter(48, 4, "Посмотрите на Исава и Якова."))
        assertEquals(23, bookAfter(23, 43, "А ты, Яков, не призывал Меня."))
        assertEquals(44, bookAfter(44, 15, "Это Иаков, пресвитер."))
    }

    @Test fun `the letter of James cited still resolves`() {
        assertEquals(listOf(Triple(59, 1, 5)), run("Послание Иакова 1 глава 5 стих."))
        assertEquals(listOf(Triple(59, 5, 14)), run("Иакова 5:14."))
    }

    // ── «вторник» — "Tuesday" ───────────────────────────────────────────────────

    @Test fun `Tuesday is not Deuteronomy`() {
        // TRACE: 2026-11-22, two announcements → Deuteronomy.
        val s = TestSticky()
        feed(s, "Похороны будут во вторник в 2 часа дня.")
        assertEquals(null, s.watchBook)
    }

    @Test fun `Deuteronomy cited still resolves`() {
        assertEquals(listOf(Triple(5, 6, 4)), run("Второзаконие 6:4."))
        assertEquals(listOf(Triple(5, 6, 5)), run("Второзакония 6 глава 5 стих."))
    }

    // ── people named in narration ───────────────────────────────────────────────

    @Test fun `a person named in the story keeps the book being read`() {
        // TRACE: John is the most frequent book switch the operator never showed (11 since 2026-11-15).
        assertEquals(45, bookAfter(45, 8, "Иоанн говорит, что Бог есть любовь."))
        assertEquals(27, bookAfter(27, 1, "Даниил был подростком, когда его увели."))
        assertEquals(16, bookAfter(16, 2, "Неемия не хотел просто слушать."))
        assertEquals(46, bookAfter(46, 15, "Пророк Исаия говорит об этом."))
        val both = reading(45, 8)
        ReferenceWatcher.process("Иоанн говорит, что Бог есть любовь.", "John says that God is love.", both, 1_000L)
        ReferenceWatcher.process("Даниил был подростком.", "Daniel was a teenager.", both, 1_000L)
        assertEquals(45, both.watchBook)
        assertEquals(4, bookAfter(4, 14, "И были еще двое других, Иисус Навин и Халев."))
    }

    @Test fun `a person named with nothing being read starts that book`() {
        // TRACE: 2026-11-15 — a Daniel sermon; the name re-armed Daniel after the book had timed out and
        // the next passage read (Daniel 5:13) was found from there.
        val s = TestSticky()
        ReferenceWatcher.process("Вы знаете, то, что делал Данил.", "You know what Daniel did.", s, 1_000L)
        assertEquals(27, s.watchBook)
    }

    @Test fun `an ordinary word does not take a keyword from the next sentence`() {
        // TRACE: 2026-11-29 — "how the devil acts. In Parallelomon, chapter 21" → Acts 21:1.
        val r = ReferenceWatcher.process(
            "посмотрим пример, как поступает дьявол. В 1 Параллелепоменон, 21 глава, с 1 по 3 стих.",
            "look at an example of how the devil acts. In Parallelomon, chapter 21, verses 1 to 3.",
            reading(58, 11),
            1_000L,
        )
        assertTrue(r.none { it.bookNum == 44 }, "$r")
        assertEquals(listOf(Triple(13, 21, 1)), r.map { it.triple() }.distinct())
    }

    @Test fun `a named book with its numbers still resolves`() {
        assertEquals(listOf(Triple(43, 3, 16)), run("Иоанн 3:16."))
        assertEquals(listOf(Triple(27, 3, 17)), run("Даниил 3 глава 17 стих."))
        assertEquals(listOf(Triple(23, 53, 5)), run("Исаия 53 глава 5 стих."))
        assertEquals(listOf(Triple(6, 1, 9)), run("Иисус Навин 1 глава 9 стих."))
        assertEquals(listOf(Triple(43, 3, 16)), run("Евангелие от Иоанна 3 глава 16 стих."))
        assertEquals(listOf(Triple(62, 1, 9)), run("Иоанн говорит в первом послании, 1 глава 9 стих."))
    }

    // ── English words on the translation track ──────────────────────────────────

    @Test fun `ordinary English words are not books`() {
        assertEquals(43, bookAfter(43, 3, "and here's a revelation from God to John"))
        assertEquals(43, bookAfter(43, 3, "a dozen photos and probably a dozen numbers"))
        assertEquals(43, bookAfter(43, 3, "the one who judges everyone impartially"))
        assertEquals(43, bookAfter(43, 3, "small acts of kindness"))
    }

    @Test fun `the English books cited still resolve`() {
        assertEquals(listOf(Triple(66, 21, 1)), run("Revelation 21:1."))
        assertEquals(listOf(Triple(44, 2, 42)), run("Acts chapter 2 verse 42."))
        assertEquals(listOf(Triple(7, 6, 12)), run("Judges 6:12."))
        assertEquals(listOf(Triple(66, 21, 2)), run("The book of Revelation, chapter 21, verse 2."))
    }
}
