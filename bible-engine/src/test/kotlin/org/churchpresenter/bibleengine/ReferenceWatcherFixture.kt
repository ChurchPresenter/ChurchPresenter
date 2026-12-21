package org.churchpresenter.bibleengine

import org.churchpresenter.bibleengine.detection.BookResolver
import org.churchpresenter.bibleengine.detection.ReferenceWatcher
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The sticky context and the sample sentences the [ReferenceWatcher] suites share. */
abstract class ReferenceWatcherFixture {

    protected class TestSticky : ReferenceWatcher.Sticky {
        override var watchBook: Int? = null
        override var watchChapter: Int? = null
        override var watchExpiresAt: Long = 0L
    }

    /**
     * A sticky pre-seeded to a live context.
     *
     * Writing the fields by hand at each call site is how a test ends up silently seeding only the
     * book and then asserting about the chapter.
     */
    protected fun sticky(book: Int? = null, chapter: Int? = null, expiresAt: Long = 0L) =
        TestSticky().also {
            it.watchBook = book
            it.watchChapter = chapter
            it.watchExpiresAt = expiresAt
        }

    /** Feeds utterances in order through one sticky context; returns all refs emitted. */
    protected fun run(vararg utterances: String, now: Long = 1_000L): List<ReferenceWatcher.Ref> =
        feed(TestSticky(), *utterances, now = now)

    /** Feeds utterances through an existing [s], returning everything emitted across them. */
    protected fun feed(s: TestSticky, vararg utterances: String, now: Long = 1_000L): List<ReferenceWatcher.Ref> {
        val all = mutableListOf<ReferenceWatcher.Ref>()
        for (u in utterances) all += ReferenceWatcher.process(u, s, now)
        return all
    }

    protected fun feedBi(
        s: TestSticky,
        vararg turns: Pair<String, String>,
        now: Long = 1_000L,
    ): List<ReferenceWatcher.Ref> {
        val all = mutableListOf<ReferenceWatcher.Ref>()
        for ((ru, en) in turns) all += ReferenceWatcher.process(ru, en, s, now)
        return all
    }

    protected fun ReferenceWatcher.Ref.triple() = Triple(bookNum, chapter, verseStart)

    // ── Synthetic test input ────────────────────────────────────────────────────
    //
    // Test inputs are the SHORTEST phrasing that still reaches the gate under test, never a verbatim
    // sermon sentence: a one-off utterance pins behaviour to that utterance instead of to the
    // pattern, and it will never recur. Each de-verbatimized test carries a `GATE:` tag naming the
    // mechanism and a `TRACE:` tag with the session id — the recorded text lives in SESSIONS.md.
    //
    // Filler must stay free of digits, epistle markers and book aliases, or it would supply
    // corroboration by accident and the negative tests would pass for the wrong reason. That
    // invariant is asserted by `neutral filler never supplies corroboration` below, so building
    // input with [bare]/[cited] enforces it structurally instead of by eyeball.

    protected val NEUTRAL_RU = listOf(
        "сегодня", "хорошо", "конечно", "братья", "сестры", "давайте", "подумаем", "вместе",
        "немного", "время", "место", "слово", "жизнь", "сердце", "истина", "путь", "человек",
        "земля", "небо", "вода",
    )

    protected val NEUTRAL_EN = listOf(
        "today", "well", "surely", "together", "little", "time", "place", "word",
        "life", "heart", "truth", "way", "person", "earth", "sky", "water",
    )

    /** [word] surrounded by neutral filler and nothing else — no digit, no marker, no keyword. */
    protected fun bare(word: String, before: Int = 1, after: Int = 1): String =
        (NEUTRAL_RU.take(before) + word + NEUTRAL_RU.takeLast(after)).joinToString(" ") + "."

    protected fun bareEn(word: String, before: Int = 1, after: Int = 1): String =
        (NEUTRAL_EN.take(before) + word + NEUTRAL_EN.takeLast(after)).joinToString(" ") + "."

    /** [word] in a minimal explicit citation — the shortest form that corroborates a book name. */
    protected fun cited(word: String, chapter: Int = 3, verse: Int = 5): String =
        "$word $chapter глава $verse стих."

    /** The dominant shape of every precision gate: the sticky must not move. */
    protected fun assertStickyHolds(book: Int, chapter: Int?, vararg utterances: String) {
        val s = sticky(book, chapter)
        val refs = feed(s, *utterances)
        assertEquals(book, s.watchBook, "sticky book moved on ${utterances.toList()} (emitted $refs)")
        assertEquals(chapter, s.watchChapter, "sticky chapter moved on ${utterances.toList()} (emitted $refs)")
    }

    @Test fun `neutral filler never supplies corroboration`() {
        // Guards [bare]/[cited]: if a filler word ever gains a digit, a marker stem or a book alias,
        // every negative test built on it would start passing for the wrong reason.
        for (w in NEUTRAL_RU + NEUTRAL_EN) {
            assertTrue(w.none { it.isDigit() }, "filler \"$w\" contains a digit")
            assertNull(BookResolver.ALIASES[w], "filler \"$w\" is a book alias")
            assertNull(BookResolver.resolveStem(w), "filler \"$w\" stems to a book")
        }
        assertTrue(run(bare("сегодня")).isEmpty(), "filler-only text must never emit")
    }

    protected fun withRegisteredBookNames(vararg names: Pair<Int, String>, body: () -> Unit) {
        BookResolver.register(names.toList())
        try {
            body()
        } finally {
            BookResolver.register(emptyList())
        }
    }

    /** Feeds a live reference first, then [line]; returns only the refs [line] itself emits. */
    protected fun withSticky(line: String): List<ReferenceWatcher.Ref> {
        val sticky = TestSticky()
        ReferenceWatcher.process("Послание к римлянам, 6 глава, 4 стих.", sticky, 1_000L)
        return ReferenceWatcher.process(line, sticky, 1_000L)
    }
}
