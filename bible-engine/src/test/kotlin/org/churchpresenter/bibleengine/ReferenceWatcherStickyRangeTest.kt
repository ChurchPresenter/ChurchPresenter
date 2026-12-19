package org.churchpresenter.bibleengine

import org.churchpresenter.bibleengine.detection.BookResolver
import org.churchpresenter.bibleengine.detection.ReferenceWatcher
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Ranges, bare chapters and bilingual disagreements heard against a live sticky context. */
class ReferenceWatcherStickyRangeTest : ReferenceWatcherFixture() {

    // ── Verse-range announcement against a live sticky (an earlier session) ────────

    @Test fun `a bare verse range binds to the sticky chapter, not as a chapter itself (real session trace)`() {
        // Real trace (S13.db, seg 797, ts_ms=1784761797829): re-reading Psalm 24 twenty
        // minutes after the first pass, the speaker announced the span without restating the chapter:
        // "стихи 3-го стиха по 6-й" = verses 3 through 6. The leading "3" was bound as a CHAPTER,
        // emitting 19:3:3 / 19:3:6 against a sticky that already knew chapter 24 — so the operator's
        // go-lives on verses 4, 5 and 6 had nothing to match. Verse keywords surround the number
        // ("стихи … стиха … по …"), so there is no ambiguity about what it is.
        val sticky = TestSticky()
        sticky.watchBook = 19
        sticky.watchChapter = 24
        val refs = ReferenceWatcher.process(
            "стихи 3-го стиха по 6-й.",
            sticky,
            now = 1_000L,
        )
        assertEquals(24, sticky.watchChapter, "the announcement names verses, so the chapter must survive")
        assertTrue(
            refs.any { it.bookNum == 19 && it.chapter == 24 && it.verseStart == 3 },
            "expected Psalm 24:3 (range to 6), got $refs",
        )
    }

    @Test fun `once a verse is bound, a trailing number never becomes a chapter`() {
        // Mechanism-level: the "bare book N = chapter" fallback must stay switched off for the rest of
        // a reference once a verse keyword has claimed a number, whatever phrasing follows. Each of
        // these announces verses of the sticky chapter, in either track's grammar.
        val phrasings = listOf(
            "стихи 3-го стиха по 6-й",
            "стих 3 по 6",
            "с 3 стиха по 6 стих",
            "verses 3 through 6",
            "verse 3 to 6",
        )
        for (text in phrasings) {
            val sticky = TestSticky()
            sticky.watchBook = 19
            sticky.watchChapter = 24
            val refs = ReferenceWatcher.process("$text.", sticky, now = 1_000L)
            assertEquals(24, sticky.watchChapter, "chapter must survive \"$text\"")
            assertTrue(
                refs.any { it.bookNum == 19 && it.chapter == 24 && it.verseStart == 3 },
                "expected Psalm 24:3 from \"$text\", got $refs",
            )
        }
    }

    @Test fun `a verse number spoken before its keyword is not discarded`() {
        // Russian puts the number first ("Псалом 23, 1 стих"), so at the verse keyword the buffer
        // holds BOTH the chapter and the verse. Taking the first as chapter and dropping the rest
        // silently lost the verse and left a chapter-only reference that never emits.
        assertEquals(Triple(19, 23, 1), run("Псалом 23, 1 стих.").single().triple())
        assertEquals(Triple(43, 3, 16), run("Иоанна 3, 16 стих.").single().triple())
        // The English order (number after the keyword) must keep working — it binds via the pending
        // keyword instead, and is the case the earlier fix was written for.
        assertEquals(Triple(19, 10, 13), run("Psalm 10, verse 13.").single().triple())
    }

    @Test fun `a bare book and number still reads as a chapter`() {
        // The other side of the same gate: with no verse bound, "book N" must still mean chapter N —
        // both when the verse follows in the same utterance and when it arrives in a later one.
        assertEquals(Triple(19, 23, 1), run("Псалом 23, 1 стих.").single().triple())
        assertTrue(
            run("Псалом 23.", "5 стих.").any { it.triple() == Triple(19, 23, 5) },
            "the bare book-number must still prime the sticky chapter for a later verse",
        )
    }

    @Test fun `открой in ordinary prose does not hijack the sticky book (real session trace)`() {
        // Real trace (sticky-log-S12.jsonl): a passage
        // about opening a door flipped the sticky from Luke 11 to Revelation. The stem
        // over-extension gate does not reach it — "откр" (the Revelation abbreviation alias) is only
        // 4 chars, and Russian verb forms sit 1-2 chars past it: "открой" is +2, under the >=3
        // threshold, so it resolved unconditionally. ("открываем"/"открывает", which stickyAudit
        // named because it reports the first matching token, are +5 and correctly gated already.)
        val sticky = TestSticky()
        sticky.watchBook = 42
        sticky.watchChapter = 11
        ReferenceWatcher.process(
            "Мы впускаем дверь и открываем дверь для Духа Святого тогда, когда Бог говорит нам. " +
                "Вот это хорошая дверь. Тогда как раз, когда грешник нечестивый, вот он должен " +
                "открыть свое сердце, когда мы говорим, чтобы сердце открой.",
            sticky,
            now = 1_000L,
        )
        assertEquals(42, sticky.watchBook, "opening a door must not make Revelation the sticky book")
        assertEquals(11, sticky.watchChapter)
    }

    @Test fun `spelled-out Откровение still resolves - it matches a longer stem than the abbreviation`() {
        // The gate keys on the short "откр" stem only. Real citations spell the book out and resolve
        // through "откровен", so they stay unconditional.
        val sticky = TestSticky()
        ReferenceWatcher.process("Читаем в Откровении.", sticky, now = 1_000L)
        assertEquals(66, sticky.watchBook)
    }

    @Test fun `the Откр abbreviation still resolves when a chapter is adjacent`() {
        val r = run("Откр 3 глава 20 стих.").single()
        assertEquals(Triple(66, 3, 20), r.triple())
    }

    @Test fun `a cited Иуда with a chapter still resolves as Jude`() {
        withRegisteredBookNames(65 to "Иуда") {
            val r = run("Иуда, 1 глава, 3 стих.").single()
            assertEquals(Triple(65, 1, 3), r.triple())
        }
    }

    @Test fun `a cited послание Иуды still resolves as Jude`() {
        // The marker noun is the corroboration the gate asks for, so the citation survives it.
        val r = run("Послание Иуды, 1 глава, 9 стих.").single()
        assertEquals(Triple(65, 1, 9), r.triple())
    }

    @Test fun `an inflected book name is still unconditional - only the bare short alias is gated`() {
        // The gate must not spread to ordinary inflected citations, which extend past their stem and
        // carry no ambiguity: "Луки"/"Марка" name a Gospel and nothing else.
        withRegisteredBookNames(65 to "Иуда", 28 to "Осия") {
            for ((text, book) in listOf("От Луки читаем." to 42, "Марка читаем сегодня." to 41)) {
                val sticky = TestSticky()
                ReferenceWatcher.process(text, sticky, now = 1_000L)
                assertEquals(book, sticky.watchBook, "inflected name must still prime the sticky: \"$text\"")
            }
        }
    }

    @Test fun `every registered short book name needs corroboration, in both branches`() {
        // Mechanism-level: whatever a module happens to name a book, a bare ≤4-char name that is
        // ordinary vocabulary must never prime the sticky on its own, and the same name with a
        // chapter number must always resolve. Iterating the table means a module registering a new
        // short name is covered without writing another test.
        val shortNames = listOf(65 to "Иуда", 28 to "Осия", 32 to "Иона", 30 to "Амос", 25 to "Плач")
        withRegisteredBookNames(*shortNames.toTypedArray()) {
            for ((book, name) in shortNames) {
                val bare = TestSticky()
                ReferenceWatcher.process("И тогда $name сказал это слово.", bare, now = 1_000L)
                assertNull(bare.watchBook, "bare \"$name\" must not prime the sticky with no citation context")

                val cited = TestSticky()
                val refs = ReferenceWatcher.process("$name, 1 глава, 2 стих.", cited, now = 1_000L)
                assertEquals(book, refs.single().bookNum, "\"$name\" with a chapter must still resolve")
            }
        }
    }

    // ── Bare chapter number before a verse keyword (an earlier session) ────────

    @Test fun `Psalm 10 verse 13 resolves chapter 10 verse 13, not transposed (real session trace)`() {
        // Real trace: DB row ts_ms=1783897645684 (session S09), the corrected/final
        // STT text. No chapter keyword for "10" — it must still bind as chapter by the universal
        // bare "book N" convention, not get swept into verseStart by the trailing "verse" keyword.
        val r = run("Psalm 10, verse 13.").single()
        assertEquals(Triple(19, 10, 13), r.triple())
    }

    @Test fun `Psalm 10 verse 30 (STT mis-hearing variant) still resolves chapter 10`() {
        // Real trace: DB row ts_ms=1783897642945, a transient partial where STT misheard "13" as
        // "30" one second before self-correcting. The engine previously parsed this as chapter=30,
        // verse=10 (transposed) — an "explicit" match, which auto-goes-live with no staging net.
        val r = run("Psalm 10, verse 30.").single()
        assertEquals(Triple(19, 10, 30), r.triple())
    }

    @Test fun `bare chapter number before a verse keyword resolves as chapter, not verse (general invariant)`() {
        // Not just Psalm 10 (the real trace) — the same "book, bare number, verse keyword with no
        // chapter keyword" shape must hold across books and both languages.
        val cases = listOf(
            Triple(19, "Псалом 10 стих 13.", Triple(19, 10, 13)),
            Triple(40, "Matthew 5 verse 3.", Triple(40, 5, 3)),
            Triple(45, "Римлянам 8 стих 28.", Triple(45, 8, 28)),
            Triple(43, "John 3 verse 16.", Triple(43, 3, 16)),
        )
        for ((_, text, expected) in cases) {
            val r = run(text).single()
            assertEquals(expected, r.triple(), "expected $expected for \"$text\", got ${r.triple()}")
        }
    }

    // Real non-reference sentences confirmed benign in past sessions. Append newly-confirmed-benign
    // trigger text here as future sessions surface it (in addition to, not instead of, a dedicated
    // named test for any actual fix) — this list is meant to keep growing every session instead of
    // coverage living only in one-off named tests. See TRAINING_PLAN.md Test Strategy.
    // Each line carries ONE trigger word in the inflection that actually misfired, in a neutral
    // frame — the frames are deliberately different from the dedicated named tests above, so a
    // corpus entry is an independent sample rather than a second run of the same assertion.
    private val NEGATIVE_CORPUS = listOf(
        "вступаем в то бытие.", // AMBIGUOUS_BOOK_FORMS: быти* = being/existence
        "эпизод был предоставлен Иоанну.", // AMBIGUOUS_BOOK_FORMS: dative of the man's name
        "молодежь споет о Христе.", // no alias at all — plain prose must stay silent
        "как можно курить в автобусе?", // ditto, unrelated vocabulary
        "поем ее в нашей Второй Церкви.", // "Второй" is an ordinal, not a numbered book
        // Stem over-extension + short real-word aliases in prose (TRAINING_PLAN Known Gaps),
        // closed by classify's over-extension / short-alias gates.
        "он открылся народу.", // откр + 3 chars
        "нужно повторить отрывок.", // a Deuteronomy stem over-extended
        "we will sing a song this morning.", // EN short alias
        "he did a good job today.", // EN short alias
        "при этом мы видим деталь.", // RU short alias
        "на уровне своего бытия.", // AMBIGUOUS_BOOK_STEMS: genitive of бытие
        "и число их было велико.", // AMBIGUOUS_BOOK_FORMS: a count, not Numbers
        "когда Иуда предал его.", // registered short name, narrated as a person
        "when Judas betrayed him.", // the EN half of the same — "judas" is a German alias
    )

    @Test fun `growing negative corpus never emits or hijacks an unset sticky book`() {
        for (line in NEGATIVE_CORPUS) {
            val sticky = TestSticky()
            val refs = ReferenceWatcher.process(line, sticky, now = 1_000L)
            assertTrue(refs.isEmpty(), "negative-corpus line should not emit: \"$line\" -> $refs")
            assertEquals(null, sticky.watchBook, "negative-corpus line should not seed an unset sticky book: \"$line\"")
        }
    }

    // ── Bilingual transcript/translation disagreement (mistranslated book) ─────

    @Test fun `transcript book wins over mistranslated translation book (1 Samuel not 1 Kings)`() {
        val sticky = TestSticky()
        val refs = ReferenceWatcher.process(
            "1-я царств, 15 глава, с 22 по 30 стих.",
            "1 Kings, chapter 15, from 22 to 30.",
            sticky,
            now = 1_000L,
        )
        assertTrue(
            refs.any { it.bookNum == 9 && it.chapter == 15 && it.verseStart == 22 && it.verseEnd == 30 },
            "expected 1 Samuel 15:22-30 from the transcript, got $refs",
        )
        assertEquals(9, sticky.watchBook, "sticky must carry the transcript's book, not the mistranslated 1 Kings")
        assertEquals(15, sticky.watchChapter)

        // A later utterance where the translation is empty/lagging must still continue against the
        // uncorrupted sticky.
        val late = ReferenceWatcher.process("31 стих.", "", sticky, now = 1_000L)
        assertTrue(
            late.any { it.bookNum == 9 && it.chapter == 15 && it.verseStart == 31 },
            "expected sticky continuation into 1 Samuel 15:31, got $late",
        )
    }

    @Test fun `transcript book wins over mistranslated translation book (Lamentations not Jeremiah)`() {
        val sticky = TestSticky()
        val refs = ReferenceWatcher.process(
            "Книга Плач Иеремии, 3 глава, 21 стих.",
            "The book Lamentations of Jeremiah, 3 chapters, 21 verses.",
            sticky,
            now = 1_000L,
        )
        assertTrue(
            refs.any { it.bookNum == 25 && it.chapter == 3 },
            "expected Lamentations 3 from the transcript, got $refs",
        )
        assertEquals(25, sticky.watchBook, "sticky must not be corrupted to Jeremiah (24)")
    }

    @Test fun `translation-only book citation is still picked up when transcript has none`() {
        // Book+chapter only (no verse spoken) never emits a Ref (see the tangent test above) — the
        // signal to check for a translation-only citation is that it still primes the sticky.
        val sticky = TestSticky()
        val refs = ReferenceWatcher.process(
            "и мы читаем",
            "1 Corinthians 11.",
            sticky,
            now = 1_000L,
        )
        assertTrue(refs.isEmpty(), "book+chapter with no verse must not emit, got $refs")
        assertEquals(46, sticky.watchBook, "translation-only book citation must still prime the sticky")
        assertEquals(11, sticky.watchChapter)

        // A later bare verse (transcript only, translation empty/lagging) resolves against it.
        val late = ReferenceWatcher.process("23 стих.", "", sticky, now = 1_000L)
        assertTrue(
            late.any { it.bookNum == 46 && it.chapter == 11 && it.verseStart == 23 },
            "expected 1 Corinthians 11:23 via the translation-primed sticky, got $late",
        )
    }

    @Test fun `agreeing tracks still combine normally`() {
        val refs = ReferenceWatcher.process(
            "Послание к римлянам, 6 глава, 4 стих.",
            "Romans chapter 6 verse 4.",
            TestSticky(),
            now = 1_000L,
        )
        assertTrue(
            refs.any { it.bookNum == 45 && it.chapter == 6 && it.verseStart == 4 },
            "expected Romans 6:4 when both tracks agree, got $refs",
        )
    }

    // ── Music precision gate ─────────────────────────────────────────────────────

    @Test fun `music segment is suppressed and does not seed sticky`() {
        val sticky = TestSticky()
        // A reference-shaped utterance that WOULD emit, but tagged as music → nothing, and it must
        // not seed the sticky context.
        val sung = ReferenceWatcher.process(
            "Матфея 7 глава 21 стих.",
            sticky,
            now = 1_000L,
            isMusic = true,
        )
        assertTrue(sung.isEmpty(), "music segment must not emit, got $sung")
        assertEquals(null, sticky.watchBook, "music must not seed the sticky book")

        // Same text as normal speech does emit — proves the gate, not the parser, suppressed it.
        val spoken = ReferenceWatcher.process("Матфея 7 глава 21 стих.", TestSticky(), now = 1_000L)
        assertTrue(
            spoken.any { it.triple() == Triple(40, 7, 21) },
            "spoken reference should emit Matthew 7:21, got $spoken",
        )
    }

    @Test fun `music gate can be disabled via Config`() {
        try {
            Config.suppressDuringMusic = false
            val r = ReferenceWatcher.process("Матфея 7 глава 21 стих.", TestSticky(), now = 1_000L, isMusic = true)
            assertTrue(r.any { it.triple() == Triple(40, 7, 21) }, "disabled gate should let it through, got $r")
        } finally {
            Config.suppressDuringMusic = true
        }
    }

    // ── Aggressiveness-gated recall: off at lower levels, on at the intended level ─

    @Test fun `normalizeStt gates э to е book resolution`() {
        // Book + chapter only (no verse) never emits a Ref, so check the sticky it primes instead.
        val line = "Послание к эфесянам, 6 глава."
        fun stickyBookChapter(): Pair<Int?, Int?> {
            val sticky = TestSticky()
            ReferenceWatcher.process(line, sticky, now = 1_000L)
            return sticky.watchBook to sticky.watchChapter
        }
        try {
            Config.applyLevel("conservative")
            assertEquals(null to null, stickyBookChapter(), "conservative must not normalize э→е")
            Config.applyLevel("balanced")
            assertEquals(49 to 6, stickyBookChapter(), "balanced should resolve Ephesians 6")
            Config.applyLevel("aggressive")
            assertEquals(49 to 6, stickyBookChapter(), "aggressive should resolve Ephesians 6")
        } finally {
            Config.applyLevel("balanced")
        }
    }

    @Test fun `inferBookAtEnd gates book named after its numbers`() {
        val line = "14 стих 3 главы Матфея."
        try {
            Config.applyLevel("balanced")
            assertTrue(
                run(line).none { it.triple() == Triple(40, 3, 14) },
                "balanced should not infer a trailing book, got ${run(line)}",
            )
            Config.applyLevel("aggressive")
            assertTrue(
                run(line).any { it.triple() == Triple(40, 3, 14) },
                "aggressive should infer Matthew 3:14, got ${run(line)}",
            )
        } finally {
            Config.applyLevel("balanced")
        }
    }

    @Test fun `gated recall does not regress precision negatives at any level`() {
        val negatives = listOf(
            "где звучали стихотворения.",
            "это самое главное.",
            "глава семьи",
            "читать стихи.",
            "хочу прочитать один стих.",
        )
        try {
            for (level in listOf("conservative", "balanced", "aggressive")) {
                Config.applyLevel(level)
                for (n in negatives) {
                    assertTrue(run(n).isEmpty(), "level=$level should not emit on \"$n\", got ${run(n)}")
                    assertTrue(
                        withSticky(n).isEmpty(),
                        "level=$level should not bind \"$n\" to sticky, got ${withSticky(n)}",
                    )
                }
            }
        } finally {
            Config.applyLevel("balanced")
        }
    }

    // ── FP gates: stem over-extension + short aliases (Known Engine Gaps, since closed) ──────

    @Test fun `short alias with adjacent number still resolves`() {
        // Gate B must not cost recall when the citation carries its number nearby.
        // (EN keyword-after-number forms like "Job chapter 3 verse 2" still mis-parse for a
        // pre-existing, unrelated reason — see the keyword-order gap note in TRAINING_PLAN.md.)
        val jobRefs = run("Job 3:2 tells us more.")
        assertTrue(
            jobRefs.any { it.bookNum == 18 && it.chapter == 3 && it.verseStart == 2 },
            "Job 3:2 should resolve, got $jobRefs",
        )
        val revRefs = run("откр 3 глава 12 стих.")
        assertTrue(revRefs.any { it.bookNum == 66 && it.chapter == 3 }, "Rev 3:12 should resolve, got $revRefs")
    }

    @Test fun `multi-word short-book aliases are not gated`() {
        val refs = run("Song of Solomon 2:1")
        assertTrue(refs.any { it.bookNum == 22 && it.chapter == 2 }, "Song of Solomon 2:1 should resolve, got $refs")
    }

    @Test fun `normal grammatical stem endings are not gated`() {
        // Extension of 1-2 chars over the stem (ordinary inflection) stays ungated.
        val refs = run("Матфея 5 глава 3 стих.")
        assertTrue(refs.any { it.bookNum == 40 && it.chapter == 5 }, "Matthew 5:3 should resolve, got $refs")
    }

    @Test fun `over-extended stems in prose never hijack the sticky`() {
        // "открылся"/"повторить" share prefixes with book stems; bare in prose they must
        // neither emit nor move the sticky book (the sticky-pollution path behind many
        // chapter-history FPs in the recorded an earlier session).
        val sticky = TestSticky()
        ReferenceWatcher.process("Послание к римлянам, 6 глава, 4 стих.", sticky, 1_000L)
        val bookBefore = sticky.watchBook
        ReferenceWatcher.process("он удостоил его тому, что открылся народу.", sticky, 2_000L)
        ReferenceWatcher.process("нужно повторить этот отрывок.", sticky, 3_000L)
        assertEquals(bookBefore, sticky.watchBook, "prose stem look-alikes must not move the sticky book")
    }

    @Test fun `short aliases in bare prose never emit or hijack - fuzz`() {
        // Mechanism-level guard over every registered single-token alias of length <= 4:
        // bare in prose (no digits, no markers) it must not emit; framing it as a citation
        // with a number must still resolve to SOME book (recall check on a sample).
        val shortAliases = BookResolver.ALIASES.keys.filter { !it.contains(' ') && it.length in 3..4 }
        assertTrue(shortAliases.isNotEmpty())
        for (alias in shortAliases) {
            val refs = run("we were talking about $alias yesterday evening.")
            assertTrue(refs.isEmpty(), "bare short alias '$alias' emitted $refs")
        }
        for (alias in shortAliases.shuffled(kotlin.random.Random(9_140_709)).take(10)) {
            val refs = run("$alias 3 глава 2 стих.")
            assertTrue(refs.isNotEmpty(), "corroborated short alias '$alias' should resolve")
        }
    }

    // ── Colon-bound citations survive trailing prose (found via DB row 843) ────────

    @Test fun `colon citation followed by prose keeps its verse`() {
        // Real transcript row 843: explicit dot-form citation + the quoted verse text. The prose
        // word after the citation used to wipe the buffered verse (name+count guard over-reach),
        // downgrading an explicit tier-1 detection to a weak staged chapter-scan.
        val ru = run("Исайя 26.3 написано так.")
        assertTrue(
            ru.any { it.bookNum == 23 && it.chapter == 26 && it.verseStart == 3 && it.tier == 1 },
            "Исайя 26.3 + prose should stay an explicit tier-1 ref, got $ru",
        )
        val en = run("Isaiah 26:3 says so.")
        assertTrue(
            en.any { it.bookNum == 23 && it.chapter == 26 && it.verseStart == 3 && it.tier == 1 },
            "Isaiah 26:3 + prose should stay an explicit tier-1 ref, got $en",
        )
    }

    @Test fun `dot between digits is citation notation`() {
        val refs = run("Псалом 118.105")
        assertTrue(
            refs.any { it.bookNum == 19 && it.chapter == 118 && it.verseStart == 105 },
            "Псалом 118.105 should resolve as chapter:verse, got $refs",
        )
    }

    @Test fun `keyword-bound numbers still drop before prose - not verses`() {
        // colonSeen is deliberately the ONLY filler-survival trigger: a chapter keyword followed
        // by an unrelated count must not fabricate a verse.
        val refs = run("Матфея 3 глава, 5 причин.")
        assertTrue(
            refs.none { it.verseStart == 5 },
            "count after keyword-bound chapter must not become verse 5, got $refs",
        )
    }

    // ── Punctuation robustness: apostrophe aliases + ё folding (an earlier audit) ──────────────

    @Test fun `ukrainian apostrophe alias resolves in both spellings`() {
        // "об'явлення" tokenizes to two tokens (apostrophe → space); the registered
        // space/deleted variants are what make the greedy join land on Revelation.
        val withApostrophe = run("Об'явлення 3 глава 12 вірш.")
        assertTrue(
            withApostrophe.any { it.bookNum == 66 && it.chapter == 3 && it.verseStart == 12 },
            "Об'явлення 3:12 should resolve, got $withApostrophe",
        )
        val without = run("Обявлення 3 глава 12 вірш.")
        assertTrue(
            without.any { it.bookNum == 66 && it.chapter == 3 && it.verseStart == 12 },
            "Обявлення 3:12 should resolve, got $without",
        )
    }

    @Test fun `ё spelling of a book name resolves`() {
        // ё→е folds before alias/stem lookup, so a ё-spelled inflection still resolves.
        val refs = run("Матфёя 5 глава 3 стих.")
        assertTrue(
            refs.any { it.bookNum == 40 && it.chapter == 5 && it.verseStart == 3 },
            "ё-spelled Матфёя should fold to Матфея and resolve, got $refs",
        )
    }

    // ── Keyword-first citations ────────

    @Test fun `keyword-first russian citation parses in order`() {
        // Was inverted before the pending-keyword fix: chapter=3, verse=26.
        val refs = run("Матфея глава 26 стих 3.")
        assertTrue(
            refs.any { it.bookNum == 40 && it.chapter == 26 && it.verseStart == 3 },
            "глава 26 стих 3 must parse as 26:3, got $refs",
        )
    }

    @Test fun `keyword-first english citation parses in order`() {
        // The remaining half of the TRAINING_PLAN keyword-order gap.
        val refs = run("Job chapter 3 verse 2.")
        assertTrue(
            refs.any { it.bookNum == 18 && it.chapter == 3 && it.verseStart == 2 },
            "Job chapter 3 verse 2 must parse as 3:2, got $refs",
        )
    }

    @Test fun `number-first forms are unchanged by pending keywords`() {
        val refs = run("Матфея 26 глава 3 стих.")
        assertTrue(
            refs.any { it.bookNum == 40 && it.chapter == 26 && it.verseStart == 3 },
            "26 глава 3 стих must still parse as 26:3, got $refs",
        )
    }

    @Test fun `pending keyword does not bind across prose`() {
        // A keyword followed by filler then an unrelated number must not fabricate a chapter.
        val refs = run("В этой главе, друзья, 26 человек.")
        assertTrue(refs.isEmpty(), "keyword across prose must not bind, got $refs")
    }

    // ── Multi-word book names and the author-name trap ────────────

    @Test fun `Плач Иеремии resolves even when both words are misinflected`() {
        // GATE: classify — BookResolver.resolveStemPhrase joins a multi-word name by per-word
        //       stem, so both halves may be inflected differently than the table spells them.
        // TRACE: S15 row 1 — the STT wrote nominative "Иеремия" where the alias
        //        "плач иеремии" needs the genitive, so the two words classified independently
        //        (Lamentations THEN Jeremiah) and interpret() kept the last book before the
        //        numbers. The whole sermon then ran against Jeremiah 3.
        //
        // The recorded text opened "прочитать сегодня книгу пророка …". That marker was dropped
        // after checking by mutation that this shorter form still fails with the stem-phrase join
        // removed — the join consumes both tokens before the corroboration gate is ever consulted,
        // so the marker was never load-bearing here.
        val refs = run("Плача Иеремия, 3 глава, 24 стих.")
        assertTrue(
            refs.any { it.triple() == Triple(25, 3, 24) },
            "Плача Иеремия 3:24 must resolve to Lamentations, got $refs",
        )
        assertTrue(refs.none { it.bookNum == 24 }, "must not also emit Jeremiah, got $refs")
    }

    @Test fun `author named in prose does not hijack the sticky book`() {
        // GATE: AMBIGUOUS_BOOK_FORMS (nominative "иеремия") + hasAmbiguousBookCorroboration's
        //       FROM_WORDS clause — a "с"-introduced number opens a verse span and must not
        //       corroborate a book named after it.
        // TRACE: S15 — preaching FROM Lamentations, each bare mention of the prophet
        //        re-pointed the sticky at Jeremiah. A bare name emits nothing by itself, so the
        //        damage only surfaced on the NEXT utterance carrying a number: "с 22 стиха" became
        //        Jeremiah 22:22, tier-1 auto-go-live.
        //
        // Three utterances is the minimum — seed, bare mention, then the FROM-bound verse — and the
        // sticky must be asserted, not just the emissions. The recorded 4th utterance repeated the
        // shape of the 2nd.
        val sticky = TestSticky()
        val refs = feed(
            sticky,
            "Плача Иеремия, 3 глава, 24 стих.",
            "Иеремия говорит о надежде.",
            "прочитаем с 22 стиха, Иеремия описывает.",
        )

        assertEquals(25, sticky.watchBook, "sticky must stay on Lamentations, got $refs")
        assertTrue(refs.none { it.bookNum == 24 }, "must never emit Jeremiah, got $refs")
        assertTrue(
            refs.any { it.bookNum == 25 && it.chapter == 3 && it.verseStart == 22 },
            "с 22 стиха must read as Lamentations 3:22, got $refs",
        )
    }

    @Test fun `explicit Jeremiah citation still resolves`() {
        // The gate above must not cost the real citation: the engine detected Jeremiah 33:3
        // correctly and the operator accepted it.
        val refs = run("Иеремия 33 глава 3 стих.")
        assertTrue(
            refs.any { it.triple() == Triple(24, 33, 3) },
            "explicit Jeremiah 33:3 must still resolve, got $refs",
        )
    }

    // ── Mechanism-level: multi-word aliases resolve under any case inflection ──────────────────

    @Test fun `every multi-word russian alias resolves through the stem-phrase index`() {
        // Invariant over the table itself, so a multi-word name added later is covered with no
        // extra test: whatever ALIASES spells, resolveStemPhrase must accept its own spelling.
        val multiWord = BookResolver.ALIASES.entries
            .filter { it.key.contains(' ') && it.key.any { c -> c in 'а'..'я' } }
        assertTrue(multiWord.isNotEmpty(), "expected multi-word Russian aliases in the table")
        for ((alias, book) in multiWord) {
            val resolved = BookResolver.resolveStemPhrase(alias.split(' '))
            // A stemmed phrase shared by two books is dropped as ambiguous by design; only assert
            // that when it DOES resolve it resolves to the right book.
            if (resolved != null) {
                assertEquals(book, resolved, "multi-word alias \"$alias\" resolved to $resolved")
            }
        }
    }

    @Test fun `multi-word aliases survive random russian case endings`() {
        // Fuzz over the same table: re-inflect each word with an arbitrary Russian ending and the
        // phrase must still name the same book — that is what "Плача Иеремия" needed and what the
        // exact-only join could not do. Seeded, so a failure reproduces.
        val endings = listOf("", "а", "и", "ю", "е", "ы", "я")
        val rnd = Random(9_140_805)
        val multiWord = BookResolver.ALIASES.entries
            .filter { it.key.contains(' ') && it.key.any { c -> c in 'а'..'я' } }
        for ((alias, book) in multiWord) {
            if (BookResolver.resolveStemPhrase(alias.split(' ')) == null) continue
            repeat(8) {
                // Only re-inflect all-Cyrillic words longer than the stemmer's 4-char floor.
                // An ordinal like "1-я" in "1-я царств" is notation, not a declinable word, and a
                // short preposition like the "от" of "от матфея" is below the floor — stemOf
                // cannot trim it, so appending an ending changes the stem itself rather than the
                // inflection. Neither is a form a speaker produces; the declinable half of every
                // such alias is still fuzzed.
                val mangled = alias.split(' ').map { w ->
                    if (w.length > 4 && w.all { c -> c in 'а'..'я' }) {
                        BookResolver.stemOf(w) + endings.random(rnd)
                    } else {
                        w
                    }
                }
                assertEquals(
                    book,
                    BookResolver.resolveStemPhrase(mangled),
                    "re-inflected \"${mangled.joinToString(" ")}\" must still name book $book",
                )
            }
        }
    }

    @Test fun `stem-phrase matching never fires on a single token`() {
        // The join must not widen what one bare word resolves to — that is the exact-alias
        // branch's job, with its own short-alias and ambiguity gates.
        assertNull(BookResolver.resolveStemPhrase(listOf("плач")))
        assertNull(BookResolver.resolveStemPhrase(listOf("иеремия")))
    }

    // ── Alias gaps found by cross-checking an externally-written regex list ───────────────────

    @Test fun `Ezekiel resolves in the correct Synodal spelling`() {
        // The table carried only the one-и typo "иезекиль", so the correct "Иезекииль" — and every
        // inflection of it — resolved to nothing at all. Both spellings must work: the STT produces
        // either.
        for (form in listOf("Иезекииль", "Иезекииля", "Иезекиль")) {
            val refs = run("$form 3 глава 5 стих.")
            assertTrue(
                refs.any { it.triple() == Triple(26, 3, 5) },
                "$form 3:5 must resolve to Ezekiel, got $refs",
            )
        }
    }

    @Test fun `genitive Второзакония is a book, not the number two`() {
        // NumberWords matches stem "втор" (2) plus any plausible ending, and "озакония" starts with
        // a vowel — so the standard Russian title of Deuteronomy parsed as the numeral 2 and never
        // reached BookResolver. Only inflected forms were hit: "Второзаконие" is an exact alias and
        // matched before the number check.
        for (form in listOf("Второзаконие", "Второзакония", "Второзаконию")) {
            val refs = run("книга $form 3 глава 5 стих.")
            assertTrue(
                refs.any { it.triple() == Triple(5, 3, 5) },
                "$form 3:5 must resolve to Deuteronomy, got $refs",
            )
        }
    }

    @Test fun `ordinal number words are still numbers`() {
        // The longest-match rule must not turn a real numeral into a book: "второй" matches the
        // number stem "втор" and the book stem "втор" at equal length, so the number wins.
        val refs = run("Матфея вторая глава пятый стих.")
        assertTrue(
            refs.any { it.triple() == Triple(40, 2, 5) },
            "spelled ordinals must still parse as chapter 2 verse 5, got $refs",
        )
    }

    @Test fun `mechanism - no Cyrillic book alias is swallowed by the number lexicon`() {
        // Invariant over the alias table itself, so the next book name that happens to start with a
        // number stem is caught here rather than in a service. A name the engine knows must never
        // be read as a numeral.
        val cyrillic = BookResolver.ALIASES.keys.filter { k -> k.all { it in 'а'..'я' || it == ' ' } }
        assertTrue(cyrillic.size > 50, "expected a substantial Cyrillic alias set, got ${cyrillic.size}")
        // ≤2-char aliases ("пс", "мк") are skipped by classify on purpose — typed-input
        // abbreviations that would fire constantly on spoken prose.
        for (alias in cyrillic.filter { !it.contains(' ') && it.length >= 3 }) {
            val refs = run("$alias 3 глава 5 стих.")
            assertTrue(
                refs.any { it.chapter == 3 && it.verseStart == 5 },
                "alias \"$alias\" resolved to no book in an explicit citation",
            )
        }
    }

    @Test fun `canonical genitive book titles resolve but stay gated in prose`() {
        // "Книга Иова"/"Книга Руфи"/"Книга Ионы" are how these books are actually named in Russian,
        // and none of them resolved. Each is <=4 chars, so it inherits the short-alias
        // corroboration gate — cited, yes; bare prose, no.
        val expected = mapOf("иова" to 18, "руфи" to 8, "ионы" to 32, "тита" to 56)
        for ((form, book) in expected) {
            val cited = run("книга $form 3 глава 5 стих.")
            assertTrue(
                cited.any { it.triple() == Triple(book, 3, 5) },
                "книга $form 3:5 must resolve to book $book, got $cited",
            )
            val sticky = TestSticky()
            ReferenceWatcher.process("и тогда $form сказал это своему другу", sticky, 1_000L)
            assertNull(sticky.watchBook, "bare \"$form\" in prose must not claim the sticky book")
        }
    }

    @Test fun `mechanism - a FROM-bound number never corroborates a book named after it`() {
        // GATE: hasAmbiguousBookCorroboration's FROM_WORDS clause. Before this test the clause was
        //       guarded by exactly ONE case (the Lamentations trace), which the mutation baseline
        //       exposed. Iterating the two tables instead means the next word added to either is
        //       covered with no extra test.
        //
        // "с N стиха <word>" opens a verse span in the book already being read, so <word> must not
        // claim the sticky; "в N главе <word>" is an ordinary chapter citation and still must.
        for ((word, book) in ReferenceWatcher.AMBIGUOUS_BOOK_FORMS) {
            for (from in listOf("с", "со")) {
                val gated = sticky(book = 45, chapter = 3)
                feed(gated, "прочитаем $from 22 стиха, $word описывает.")
                assertEquals(
                    45,
                    gated.watchBook,
                    "\"$from 22 стиха\" must not corroborate \"$word\" into book $book",
                )
            }
            val corroborated = sticky(book = 45, chapter = 3)
            feed(corroborated, "в 22 главе $word написано.")
            assertEquals(
                book,
                corroborated.watchBook,
                "an ordinary chapter citation must still resolve \"$word\" to book $book",
            )
        }
    }

    @Test fun `a book named before a bare epistle marker defaults to the first epistle`() {
        val r = run("Пётр пишет в послании, в третьей главе первом стихе,")
        assertTrue(r.any { it.triple() == Triple(60, 3, 1) }, "expected 1 Peter 3:1, got $r")
    }

    @Test fun `an ordinal between the book and the marker picks that epistle`() {
        val r = run("Пётр пишет во втором послании, в третьей главе первом стихе,")
        assertTrue(r.any { it.triple() == Triple(61, 3, 1) }, "expected 2 Peter 3:1, got $r")
    }

    @Test fun `a family with no unnumbered meaning needs the ordinal ahead of the marker`() {
        val r = run("Тимофею пишет во втором послании, в первой главе пятом стихе,")
        assertTrue(r.any { it.triple() == Triple(55, 1, 5) }, "expected 2 Timothy 1:5, got $r")
    }

    @Test fun `a book name followed by ordinary words is not an epistle`() {
        val r = run("Иоанн говорит хорошо, в первой главе шестом стихе,")
        assertTrue(r.none { it.bookNum == 62 }, "no epistle marker, got $r")
    }

    @Test fun `a spelled-out number beside a chapter keyword corroborates an ambiguous book form`() {
        val after = sticky(book = 45, chapter = 3)
        feed(after, "в третьей главе иеремия написано.")
        assertEquals(24, after.watchBook)

        val before = sticky(book = 45, chapter = 3)
        feed(before, "глава третья иеремия написано.")
        assertEquals(24, before.watchBook)
    }

    @Test fun `a spelled-out count with no keyword does not corroborate an ambiguous book form`() {
        val s = sticky(book = 45, chapter = 3)
        feed(s, "три человека иеремия написано.")
        assertEquals(45, s.watchBook)
    }
}
