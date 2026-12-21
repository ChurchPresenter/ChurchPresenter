package org.churchpresenter.bibleengine

import org.churchpresenter.bibleengine.detection.BookResolver
import org.churchpresenter.bibleengine.detection.ReferenceWatcher
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReferenceWatcherTest : ReferenceWatcherFixture() {

    // ── Single-utterance explicit references (from real transcripts) ────────────

    @Test fun `Matthew 28 18 with keywords`() {
        val r = run("Евангелие от Матфея, 28 глава, 18 стиха.").single()
        assertEquals(Triple(40, 28, 18), r.triple())
        assertEquals(1, r.tier)
    }

    @Test fun `inflected book without от`() {
        val r = run("Евангелие Матфея, 28 глава, 19 стих").single()
        assertEquals(Triple(40, 28, 19), r.triple())
    }

    @Test fun `digit ordinal book chapter verse`() {
        // "1 Петра 3-я глава 21-й стих" — exercises digit-ordinal stripping (3-я→3, 21-й→21)
        val r = run("1 Петра 3-я глава 21-й стих.")
        assertTrue(r.any { it.triple() == Triple(60, 3, 21) }, "expected 1 Peter 3:21, got $r")
    }

    @Test fun `range with по`() {
        val r = run("Евангелие от Марка, 16 глава, 15 по 16 стих.").single()
        assertEquals(Triple(41, 16, 15), r.triple())
        assertEquals(16, r.verseEnd)
    }

    @Test fun `hyphen range`() {
        val r = run("Деяния 2 глава 37-38 стихи").single()
        assertEquals(Triple(44, 2, 37), r.triple())
        assertEquals(38, r.verseEnd)
    }

    @Test fun `с N по M range`() {
        val r = run("Деяние 16 глава с 30 по 31 стих").single()
        assertEquals(Triple(44, 16, 30), r.triple())
        assertEquals(31, r.verseEnd)
    }

    // ── Word-number ordinals ────────────────────────────────────────────────────

    @Test fun `chapter and verse as ordinal words`() {
        // "Десятая глава, девятый-десятой стихи" → 10:9-10 (sticky book from previous line)
        val r = run("послание к римлянам.", "Десятая глава, девятый-десятой стихи.")
        assertTrue(
            r.any { it.bookNum == 45 && it.chapter == 10 && it.verseStart == 9 && it.verseEnd == 10 },
            "expected Romans 10:9-10, got $r",
        )
    }

    // ── Sticky verse-by-verse reading (the Daniel 6 chain) ──────────────────────

    @Test fun `verse by verse reading keeps book and chapter`() {
        val refs = run(
            "Место, которое записано в книге пророка Даниила.",
            "Мы с вами прочитаем всю 6 главу.",
            "6 стих.",
            "8 стих.",
            "Семнадцатый стих и принесен был камень.",
            "23 стих.",
        )
        val verses = refs.filter { it.bookNum == 27 && it.chapter == 6 }.mapNotNull { it.verseStart }
        assertTrue(verses.containsAll(listOf(6, 8, 17, 23)), "expected Daniel 6:6/8/17/23, got $refs")
    }

    // ── Split across utterances ─────────────────────────────────────────────────

    @Test fun `book then chapter verse next utterance`() {
        val r = run("...Павла к римлянам, 6 глава, несколько стихов.", "Четвертый стих.")
        assertTrue(
            r.any { it.bookNum == 45 && it.chapter == 6 && it.verseStart == 4 },
            "expected Romans 6:4, got $r",
        )
    }

    @Test fun `book plus chapter with no verse yet does not emit, but still primes the sticky`() {
        // The speaker announces the book+chapter, then goes on a tangent before reading the verse —
        // nothing should appear on screen (no fabricated "verse 1"), but the sticky context must
        // still be primed so the eventual bare verse resolves against it.
        val sticky = TestSticky()
        val announced = ReferenceWatcher.process("1 Коринфянам, 11 глава.", sticky, now = 1_000L)
        assertTrue(announced.isEmpty(), "book+chapter with no verse must not emit, got $announced")
        assertEquals(46, sticky.watchBook)
        assertEquals(11, sticky.watchChapter)

        val afterTangent = ReferenceWatcher.process("23 стих.", sticky, now = 1_000L)
        assertTrue(
            afterTangent.any { it.triple() == Triple(46, 11, 23) },
            "expected 1 Corinthians 11:23 once the verse is read, got $afterTangent",
        )
    }

    // ── Precision (must NOT emit) ───────────────────────────────────────────────

    @Test fun `bare number in prose does not emit`() {
        assertTrue(run("У меня было три причины так поступить.").isEmpty())
        assertTrue(run("Прошло двадцать лет с того дня.").isEmpty())
    }

    @Test fun `book plus number plus noun does not emit`() {
        // "Марк 5 человек" — a name + count, not Mark 5
        assertTrue(run("Марк 5 человек пришли сегодня.").isEmpty())
    }

    @Test fun `stale sticky expires`() {
        val sticky = TestSticky()
        ReferenceWatcher.process("книга пророка Даниила, 6 глава.", sticky, now = 1_000L)
        // Much later, a bare verse with no book should NOT bind to the expired Daniel context.
        val late = ReferenceWatcher.process("18 стих.", sticky, now = 1_000L + 10 * 60_000L)
        assertTrue(late.isEmpty(), "stale context should have expired, got $late")
    }

    // ── Precision negatives: стих*/глав* look-alikes ────────────────────────────
    // Look-alike words and bare verse/chapter words with no real number must NOT emit,
    // both standalone and when a live sticky context is present (so they can't bind to it).

    private fun assertNoEmit(line: String) {
        assertTrue(run(line).isEmpty(), "standalone should not emit: \"$line\" → ${run(line)}")
        assertTrue(withSticky(line).isEmpty(), "should not bind to sticky: \"$line\" → ${withSticky(line)}")
    }

    @Test fun `стихотворение look-alike does not emit`() {
        assertNoEmit("звучали стихотворения.")
        assertNoEmit("молитвы, стихотворение, слово.")
        assertNoEmit("за все стихотворения.")
    }

    @Test fun `главное look-alike does not emit`() {
        assertNoEmit("это самое главное.")
    }

    @Test fun `глава семьи with no real number does not emit`() {
        // GATE: NumberWords.NOT_NUMBERS — "семьи" (family) collides with the stem "семь" (7).
        //
        // Asserting only "nothing was emitted" does NOT guard this: with the entry removed, "глава
        // семьи" reads as chapter 7, which has no verse and so emits nothing either — the test
        // stayed green with NOT_NUMBERS emptied. The sticky is where the difference shows.
        assertNoEmit("глава семьи жертвовать собой.")
        assertNoEmit("глава семьи")
        val sticky = sticky(book = 45)
        feed(sticky, "глава семьи жертвовать собой.")
        assertNull(sticky.watchChapter, "\"семьи\" must not be read as the number 7")
    }

    @Test fun `bare plural стихи with no number does not emit`() {
        assertNoEmit("читать стихи, рисовать.")
    }

    @Test fun `bare один стих and этот стих do not emit`() {
        assertNoEmit("хочу прочитать один стих.")
        assertNoEmit("этот стих был чужой.")
    }

    // ── Epistle (ordinal) disambiguation — 1/2/3 John, 1/2 Peter (an earlier study §2) ──────────

    @Test fun `Послание Иоанна resolves to the epistle not the gospel`() {
        // "1 Послание Иоанна, 4 глава, 3 стиха" → 1 John 4:3 (62), NOT John 4:3 (43).
        val r = run("1 Послание Иоанна, 4 глава, 3 стиха.").single()
        assertEquals(Triple(62, 4, 3), r.triple())
    }

    @Test fun `bare Послание Иоанна defaults to 1 John`() {
        val r = run("Послание Иоанна, 4 глава, 15 стих.").single()
        assertEquals(Triple(62, 4, 15), r.triple())
    }

    @Test fun `2-е Послание Иоанна selects the second epistle`() {
        val r = run("2 Послание Иоанна, 1 глава, 6 стих.").single()
        assertEquals(Triple(63, 1, 6), r.triple())
    }

    @Test fun `digit-adjacent 1 Иоанна locks canonical id 62`() {
        // "1-е Иоанна 4:15" — digit adjacency already joins via the alias; lock the canonical id so
        // the CP-side positional map (62 → 1 John index 61) has a trustworthy ground truth.
        val r = run("1-е Иоанна 4:15.").single()
        assertEquals(62, r.bookNum)
    }

    @Test fun `Первое Иоанна word-ordinal resolves to the epistle`() {
        val r = run("Первое Иоанна, 4 глава, 15 стих.").single()
        assertEquals(Triple(62, 4, 15), r.triple())
    }

    @Test fun `Послание Петра resolves to 1 Peter`() {
        val r = run("Послание Петра, 1 глава, 3 стих.").single()
        assertEquals(Triple(60, 1, 3), r.triple())
    }

    @Test fun `Второе Петра word-ordinal selects 2 Peter`() {
        val r = run("Второе Петра, 1 глава, 3 стих.").single()
        assertEquals(Triple(61, 1, 3), r.triple())
    }

    @Test fun `gospel of John is preserved without an epistle marker`() {
        // "Евангелие от Иоанна, 3 глава, 16 стих" must stay the Gospel (43), not become an epistle.
        val r = run("Евангелие от Иоанна, 3 глава, 16 стих.").single()
        assertEquals(Triple(43, 3, 16), r.triple())
    }

    @Test fun `bare Иоанна with no marker stays the gospel`() {
        val r = run("Иоанна, 3 глава, 16 стих.").single()
        assertEquals(Triple(43, 3, 16), r.triple())
    }

    @Test fun `engine canonical names confirm the 1 John mapping (study §1 ground truth)`() {
        // Closes the CP-side loop: the engine emits canonical id 62 and 62 is "1 John" in canonical
        // order, so CP's positional map (index = id - 1 = 61) lands on 1 John.
        assertEquals("1 John", BookResolver.canonicalName(62))
        assertEquals("James", BookResolver.canonicalName(59))
        assertEquals("2 Corinthians", BookResolver.canonicalName(47))
    }

    // ── Numbered-book (ordinal) disambiguation beyond John/Peter ────────────────

    @Test fun `Первая книга царств resolves to 1 Samuel, not left unresolved`() {
        // The real trigger from an earlier session log: spelled ordinal + "книга" + stem, with
        // no digit anywhere — the abbreviated "1-я царств" alias never fires here.
        val r = run("Первая книга царств, 15 глава, с 22 по 30 стих.").single()
        assertEquals(Triple(9, 15, 22), r.triple())
        assertEquals(30, r.verseEnd)
    }

    @Test fun `Первое Коринфянам resolves to 1 Corinthians with no книга filler`() {
        val r = run("Первое Коринфянам, 11 глава, 23 стих.").single()
        assertEquals(Triple(46, 11, 23), r.triple())
    }

    @Test fun `Третья царств resolves to 1 Kings (Synodal 3rd Kingdoms) and primes the sticky`() {
        val sticky = TestSticky()
        val refs = ReferenceWatcher.process("Третья царств, 4 глава.", sticky, now = 1_000L)
        assertTrue(refs.isEmpty(), "book+chapter with no verse must not emit, got $refs")
        assertEquals(11, sticky.watchBook)
        assertEquals(4, sticky.watchChapter)
    }

    @Test fun `book, chapter, and verse each resolve independently across separate utterances`() {
        // Real speech rarely announces a full reference as one clean phrase — book, chapter, and
        // verse are usually spoken as separate utterances, often with a tangent in between. Neither
        // of the first two utterances should show anything on screen (no book/chapter alone, and no
        // fabricated verse 1 for the chapter-only continuation) — only the third, once a real verse
        // is finally spoken, should resolve.
        val sticky = TestSticky()
        val bookOnly = ReferenceWatcher.process("Первая книга царств.", sticky, now = 1_000L)
        assertTrue(bookOnly.isEmpty(), "book alone must not emit, got $bookOnly")
        assertEquals(9, sticky.watchBook)

        val chapterOnly = ReferenceWatcher.process("15 глава.", sticky, now = 1_000L)
        assertTrue(
            chapterOnly.isEmpty(),
            "chapter-only continuation must not emit a fabricated verse, got $chapterOnly",
        )
        assertEquals(15, sticky.watchChapter)

        val verseOnly = ReferenceWatcher.process("22 стих.", sticky, now = 1_000L)
        assertTrue(
            verseOnly.any { it.triple() == Triple(9, 15, 22) },
            "expected 1 Samuel 15:22 once the verse is finally spoken, got $verseOnly",
        )
    }

    @Test fun `bare numbered book with a marker but no ordinal stays unresolved`() {
        // Unlike John/Peter, «книга царств» / bare «Коринфянам» has no default "means the 1st"
        // convention — resolving here would guess wrong as often as right, so it must stay silent
        // (the existing, accepted "bare ambiguous numbered book" gap). Checking the sticky directly
        // (not just refs.isEmpty()) matters: book+chapter-with-no-verse never emits a Ref regardless
        // of which book resolved (see the "primes the sticky" tests above), so an empty refs list
        // alone wouldn't catch a regression where "царств"/"коринфянам" wrongly resolved anyway.
        val sticky1 = TestSticky()
        val refs1 = ReferenceWatcher.process("Книга царств, 15 глава.", sticky1, now = 1_000L)
        assertTrue(refs1.isEmpty())
        assertEquals(null, sticky1.watchBook, "bare «книга царств» must stay unresolved, not default to 1 Samuel")

        val sticky2 = TestSticky()
        val refs2 = ReferenceWatcher.process("Коринфянам, 11 глава.", sticky2, now = 1_000L)
        assertTrue(refs2.isEmpty())
        assertEquals(null, sticky2.watchBook, "bare «Коринфянам» must stay unresolved, not default to 1 Corinthians")
    }

    // ── Same-book re-mention must not clobber a just-set sticky chapter (an earlier study) ────

    @Test fun `trailing book mention after its own chapter number does not wipe the chapter just set`() {
        // GATE: emit — a same-book re-mention carrying no chapter of its own must not undo the
        //       chapter the same call just set (ReferenceWatcher.emit, `resolvedChapter`).
        // TRACE: S07 — RU's "N главе <Книга-genitive>" word order names the chapter
        //        BEFORE the book, so the book atom's end-of-segment flush nulled chapter 21.
        val sticky = sticky(book = 66, chapter = 20)
        val refs = feed(sticky, "в 21 главе Откровения.")
        assertTrue(refs.isEmpty(), "book+chapter with no verse must not emit, got $refs")
        assertEquals(66, sticky.watchBook)
        assertEquals(21, sticky.watchChapter, "trailing same-book re-mention must not wipe the chapter just set")
    }

    @Test fun `bilingual track's own book re-mention does not wipe a chapter set earlier in the same call`() {
        // GATE: emit — as above, but reached through the EN track's keyword-before-number order,
        //       whose "in" fillers wipe the buffered numbers before the segment-end flush.
        // TRACE: S07 — prevChapter=12 → newChapter=null. Kept bilingual: the gate has
        //        to hold on the transcript+translation concatenation, which no single-track test
        //        exercises.
        val sticky = TestSticky()
        val refs = feedBi(
            sticky,
            "в книге Бытия, в 12 главе, в 5 стихе." to
                "in the book of Genesis, in chapter 12, in verse 5.",
        )
        assertTrue(
            refs.any { it.triple() == Triple(1, 12, 5) },
            "expected Genesis 1 12:5 to have been emitted, got $refs",
        )
        assertEquals(1, sticky.watchBook)
        assertEquals(12, sticky.watchChapter, "EN track's own re-mention of the same book must not wipe chapter 12")
    }

    @Test fun `genuinely different book still resets a stale carried chapter`() {
        // Guards the original behavior the buggy branch was defending: a real book change must still
        // drop a stale chapter rather than let it bind to the new book.
        val sticky = TestSticky()
        sticky.watchBook = 27
        sticky.watchChapter = 6
        val refs = ReferenceWatcher.process("Послание к римлянам.", sticky, now = 1_000L)
        assertTrue(refs.isEmpty())
        assertEquals(45, sticky.watchBook, "book must switch to Romans")
        assertEquals(null, sticky.watchChapter, "a genuinely new book must still drop the stale chapter")
    }

    // ── Ambiguous common-word RU aliases need corroborating context (an earlier study) ─────────

    @Test fun `bare dative Иоанну narrating the apostle does not hijack the sticky book`() {
        // GATE: classify/hasAmbiguousBookCorroboration — "иоанну" is the dative of the man's name;
        //       only a nearby digit or citation marker makes it the Gospel (AMBIGUOUS_BOOK_FORMS).
        // TRACE: S07 — two false flips, 66→43 and 25→43, narrating the apostle.
        //        Both collapse to the same shape, so one bare-word case covers them.
        assertStickyHolds(66, 21, bare("иоанну"))
        assertStickyHolds(25, 3, bare("иоанну", before = 2, after = 2))
    }

    @Test fun `бытие as ordinary vocabulary does not hijack the sticky book`() {
        // GATE: same — "бытие" means "being/existence" at least as often as it names Genesis.
        // TRACE: S07 — 43→1 false flip off a machine-translation tail.
        assertStickyHolds(43, 3, bare("бытие"))
    }

    @Test fun `digit-adjacent бытие still resolves as Genesis`() {
        val r = run("Бытие, 1 глава, 1 стих.").single()
        assertEquals(Triple(1, 1, 1), r.triple())
    }

    @Test fun `digit-adjacent dative Иоанну still resolves when corroborated`() {
        val r = run("Иоанну, 3 глава, 16 стих.").single()
        assertEquals(Triple(43, 3, 16), r.triple())
    }

    @Test fun `marker-adjacent быт abbreviation still resolves as Genesis`() {
        val sticky = TestSticky()
        val refs = ReferenceWatcher.process("Книга Быт, 3 глава.", sticky, now = 1_000L)
        assertTrue(refs.isEmpty())
        assertEquals(1, sticky.watchBook, "«книга» marker should corroborate the abbreviation «Быт»")
    }

    // ── Mechanism-level generalization (an earlier study §3) — test the underlying rule across
    // many books/words instead of only the specific transcripts that first exposed it, so the next
    // word/book that falls into the same trap is caught before a live session hits it. ──────────

    @Test fun `same-book reflush preserves chapter across a range of books (general invariant)`() {
        // Not just Revelation/Genesis (the two real traces) — the same "book named again, trailing
        // its own chapter number, with no chapter of its own" shape must hold for any book.
        val cases = listOf(
            Triple(66, "Откровения", 21),
            Triple(1, "Бытия", 12),
            Triple(45, "Римлянам", 8),
            Triple(40, "Матфея", 5),
        )
        for ((book, genitive, chapter) in cases) {
            val sticky = TestSticky()
            sticky.watchBook = book
            sticky.watchChapter = 1 // a different "old" chapter, distinct from the one being set
            val refs = ReferenceWatcher.process("Мы читаем об этом в $chapter главе $genitive.", sticky, now = 1_000L)
            assertTrue(refs.isEmpty(), "book+chapter with no verse must not emit for book $book, got $refs")
            assertEquals(book, sticky.watchBook, "book should stay $book")
            assertEquals(
                chapter,
                sticky.watchChapter,
                "chapter $chapter must survive the trailing same-book re-mention for book $book",
            )
        }
    }

    @Test fun `every recorded same-book chapter-clear shape stays fixed`() {
        // GATE: emit — the same reflush as the invariant above, in the three SHAPES that invariant
        //       does not generate. Kept as a table for that reason, not because they are recorded.
        // TRACE: S07 — its four CHAPTER-CLEARED rows collapse to three shapes; the
        //        fourth repeated the first. That log is a frozen pre-fix artifact, so re-auditing it
        //        can never show the fix working — these assertions are what prove it.
        val cases = listOf(
            // book named twice in one breath, then its own chapter and verse
            Triple(42, 9, "Евангелие от Луки, откройте Евангелие от Луки на 9 главе. 9 глава, 51 стих."),
            // oblique-case re-mention carrying a bare ordinal and no chapter keyword
            Triple(20, 3, "и в притчах мы читаем 3-й."),
            // re-mention with no number at all
            Triple(1, 12, "и вот в книге Бытие."),
        )
        for ((book, chapter, text) in cases) {
            val sticky = TestSticky()
            sticky.watchBook = book
            sticky.watchChapter = chapter
            ReferenceWatcher.process(text, sticky, now = 1_000L)
            assertEquals(book, sticky.watchBook, "book $book must survive: \"$text\"")
            assertEquals(chapter, sticky.watchChapter, "chapter $chapter must survive: \"$text\"")
        }
    }

    @Test fun `ambiguous alias table never hijacks the sticky book without corroborating context (fuzz)`() {
        // Iterates ReferenceWatcher.AMBIGUOUS_BOOK_FORMS itself rather than hardcoding "иоанну"/
        // "бытие" — any future word added to that table is automatically covered by this test with
        // no extra work. Fixed seed for reproducibility; fillers deliberately contain no digits, no
        // epistle markers, and no book names/aliases, so corroboration can never trigger by accident.
        val fillers = NEUTRAL_RU
        val rnd = Random(9_140_705)
        for ((word, book) in ReferenceWatcher.AMBIGUOUS_BOOK_FORMS) {
            repeat(50) {
                val before = List(rnd.nextInt(4)) { fillers[rnd.nextInt(fillers.size)] }
                val after = List(rnd.nextInt(4)) { fillers[rnd.nextInt(fillers.size)] }
                val sentence = (before + word + after).joinToString(" ") + "."
                val sticky = TestSticky()
                sticky.watchBook = 45 // Romans — distinct from every AMBIGUOUS_BOOK_FORMS target book
                sticky.watchChapter = 3
                ReferenceWatcher.process(sentence, sticky, now = 1_000L)
                assertEquals(
                    45,
                    sticky.watchBook,
                    "bare \"$word\" with no corroboration must not hijack the sticky to book $book: \"$sentence\"",
                )
            }
        }
    }

    @Test fun `ambiguous alias table resolves once corroborated by a nearby digit (fuzz)`() {
        // Proves the corroboration gate isn't just permanently closed — same table, same fillers,
        // this time with an adjacent chapter number.
        val fillers = NEUTRAL_RU.take(6)
        val rnd = Random(9_140_705)
        for ((word, book) in ReferenceWatcher.AMBIGUOUS_BOOK_FORMS) {
            repeat(20) {
                val before = List(rnd.nextInt(3)) { fillers[rnd.nextInt(fillers.size)] }
                val chapterNum = rnd.nextInt(1, 20)
                val sentence = (before + word + chapterNum.toString() + "глава").joinToString(" ") + "."
                val sticky = TestSticky()
                val refs = ReferenceWatcher.process(sentence, sticky, now = 1_000L)
                assertTrue(refs.isEmpty(), "book+chapter alone must not emit, got $refs for \"$sentence\"")
                assertEquals(
                    book,
                    sticky.watchBook,
                    "digit-adjacent \"$word\" should resolve to book $book: \"$sentence\"",
                )
            }
        }
    }

    // ── Inflected ambiguous words (an earlier session, AMBIGUOUS_BOOK_STEMS) ────

    @Test fun `genitive бытия as ordinary vocabulary does not clear sticky chapter mid-passage (real session trace)`() {
        // GATE: AMBIGUOUS_BOOK_STEMS — "бытия" is the genitive of "бытие" (being/existence) and
        //       reaches the stem path, which the exact-token gate does not cover.
        // TRACE: S09 — the MT of "...level of his being" resolved as Genesis and
        //        nulled the sticky chapter mid-Psalm-14.
        //
        // The ambiguous word must stay >2 tokens from any digit — inside that window the
        // corroboration gate admits it and the test would pass for the wrong reason. [bare] has no
        // digits at all. A trailing citation was tried and removed: "… Псалом 14." re-establishes
        // chapter 14 on its own and masks the very clearing this guards, so the test stayed green
        // with AMBIGUOUS_BOOK_STEMS emptied. Found by mutation, not by reading.
        assertStickyHolds(19, 14, bare("бытия"))
        assertStickyHolds(19, 14, bare("бытия", before = 2, after = 2))
    }

    @Test fun `digit-adjacent genitive бытия still resolves as Genesis`() {
        val r = run("Бытия, 1 глава, 1 стих.").single()
        assertEquals(Triple(1, 1, 1), r.triple())
    }

    // ── English short aliases on the translation track ────────────────
    //
    // The ≤4-char gate is keyed on the exact token, so an English plural or possessive walks straight
    // past it — "song" is gated, "songs" is not. And a Bible *version* name carries a book name
    // inside it. Both shapes are from real translation-track traces across the archive.

    @Test fun `plural singing vocabulary does not become Song of Solomon (real session traces)`() {
        // GATE: isShortAlias — a plural inherits the gate its singular has ("song" ≤4 chars).
        // TRACE: S08, S09, S12 — three services, one
        //        shape; the plural is the whole trigger, so one filler frame per form is enough.
        for (text in listOf(
            "two songs.",
            bareEn("songs"),
            bareEn("songs", before = 2, after = 2),
        )) {
            val sticky = TestSticky()
            ReferenceWatcher.process(text, sticky, now = 1_000L)
            assertNull(sticky.watchBook, "ordinary singing vocabulary must not prime a book: \"$text\"")
        }
    }

    @Test fun `a possessive of a short alias is gated like the singular`() {
        // GATE: isShortAlias — a possessive inherits the gate its singular has ("job" ≤4 chars).
        // TRACE: S08 — "Job's first trial…" primed Job off ordinary narration.
        val sticky = TestSticky()
        feed(sticky, bareEn("job's"))
        assertNull(sticky.watchBook)
    }

    @Test fun `a bible version name is not a citation (real session trace)`() {
        // GATE: isVersionNamePart — a book name inside a VERSION name names the module being read
        //       from, not a citation.
        // TRACE: S09 — mid-Psalm-14 the sticky book flipped to James for the rest of
        //        the passage. The real citation must still win in the same utterance, so the Psalm
        //        stays in the input.
        val sticky = TestSticky()
        feed(sticky, "Psalm 14, New King James version.")
        assertEquals(19, sticky.watchBook, "the citation is Psalm 14; \"King James\" names a version")
        // (The chapter does not survive here: prose after a bare number drops it by design — see the
        // colon-only exception in interpret's Filler branch. The book is what mattered for this bug.)
    }

    @Test fun `genuine English citations still resolve`() {
        // The recall guard for the three gates above — the marker words ("Gospel of", "book of")
        // are load-bearing here, unlike in the negatives, so they stay.
        assertEquals(42, run("the Gospel of Luke, chapter 21, verse 28.").single().bookNum)
        assertEquals(Triple(42, 11, 24), run("Luke, chapter 11, verses 24 through 26.").single().triple())
        val psalms = TestSticky()
        feed(psalms, "in the book of Psalms.")
        assertEquals(19, psalms.watchBook, "an explicit \"book of Psalms\" marker is a real citation")
        assertEquals(Triple(59, 1, 5), run("James, chapter 1, verse 5.").single().triple())
    }

    // ── SPB-registered short aliases that are their own stem ─────
    //
    // BookResolver.register() folds every loaded SPB module's book names into the alias table at
    // startup, so what the engine resolves live is wider than the static table these tests otherwise
    // see. The Russian Synodal module names book 65 "Иуда" and book 28 "Осия" — both ordinary words
    // (Judas the man; a "stubbornness"-adjacent noun) and both ≤4 chars, i.e. exactly the shape the
    // corroboration gate exists for. [withRegisteredBookNames] reproduces that startup state.

    @Test fun `Иуда naming the betrayer does not hijack the sticky book (real session trace)`() {
        // GATE: classify — an SPB-registered ≤4-char name reaches only the stem fallback, which the
        //       exact branch's short-alias refusal must not re-admit (`unvettedShortName`).
        // TRACE: S12 — a sermon illustration about Judas Iscariot flipped the sticky
        //        from Song of Solomon to Jude, nothing emitted, no citation in either track.
        //        Kept bilingual: the gate has to hold on the concatenated tracks — and that is what
        //        caught the EN half. "judas" is the GERMAN alias for Jude, 5 chars, so it cleared
        //        the short-alias gate and primed Jude off the English word for the betrayer. The
        //        original recorded MT garbled that word, so no test had ever exercised it.
        withRegisteredBookNames(65 to "Иуда") {
            val sticky = sticky(book = 22, chapter = 2)
            feedBi(sticky, bare("иуда") to bareEn("judas"))
            assertEquals(22, sticky.watchBook, "narrating Judas must not make Jude the sticky book")
            assertEquals(2, sticky.watchChapter)
        }
    }

    @Test fun `осия as ordinary vocabulary does not hijack the sticky book (real session trace)`() {
        // The same mechanism, found first: sticky-log-S09 flipped to Hosea and held it
        // as the wrong sticky book for ~40 minutes, taking a cluster of Psalm 14 references down with
        // it (TRAINING_PLAN's "short-alias corroboration too loose" gap).
        withRegisteredBookNames(28 to "Осия") {
            val sticky = sticky(book = 19, chapter = 14)
            feed(sticky, bare("осия"))
            assertEquals(19, sticky.watchBook)
            assertEquals(14, sticky.watchChapter)
        }
    }

    @Test fun `a from-the-first-verse opener is a verse, not a chapter (real session trace)`() {
        // GATE: interpret `fromMark` — a "с"/"from" ordinal opens a VERSE span, so it must not be
        //       taken as the chapter when the book was named earlier in the same accumulated text.
        // TRACE: S13 seg 635 — the MT "From the first verse" carries no chapter at
        //        all; the branch took the verse ordinal as chapter and emitted 19:1:1 tier-2
        //        (auto-go-live) mid-Psalm-23.
        //
        // The EN track's number-BEFORE-book order ("The 23rd Psalm") is load-bearing and was found
        // by mutation, not by reading: with the plainer "Psalm 23." the gate is never reached and
        // this test passes with `fromMark` deleted. Two short sentences per track is the minimum
        // that still reproduces — the book must be named earlier in the SAME accumulated text.
        val sticky = TestSticky()
        val refs = feedBi(
            sticky,
            "Псалом 23. С первого стиха." to "The 23rd Psalm. From the first verse.",
        )
        assertEquals(23, sticky.watchChapter, "\"from the first verse\" names a verse, not chapter 1")
        assertTrue(refs.any { it.triple() == Triple(19, 23, 1) }, "expected Psalm 23:1, got $refs")
        assertTrue(refs.none { it.chapter == 1 }, "nothing in Psalm 1 may be cited: $refs")
    }

    @Test fun `с первого стиха after a chapter announcement still reads as verse 1`() {
        val r = run("Псалом 23. С первого стиха.")
        assertTrue(r.any { it.triple() == Triple(19, 23, 1) }, "expected Psalm 23:1, got $r")
    }

    @Test fun `an epistle named before its ordinal resolves to the epistle, not the gospel`() {
        // Real trace (S13.db row 928): "Иоанн говорит в первом послании, в первой главе
        // шестом стихе" — the book is named FIRST and the ordinal+marker follow it. resolveNumberedBookAt
        // only looks backwards ("первое послание Иоанна"), so this resolved to the Gospel and shipped as
        // an explicit tier-1, i.e. straight to the screen. The reverse lookup found the real verse
        // (1 John 1:6) from the quoted text moments later, which is how the mistake is visible at all.
        val r = run("Иоанн говорит в первом послании, в первой главе шестом стихе,")
        assertTrue(
            r.any { it.triple() == Triple(62, 1, 6) },
            "expected 1 John 1:6 (book 62), got $r",
        )
        assertTrue(r.none { it.bookNum == 43 }, "the Gospel of John must not be emitted here: $r")
    }

    @Test fun `a gospel citation with no epistle marker still resolves to the gospel`() {
        // The guard for the fix above: an ordinary Gospel citation must be untouched.
        assertEquals(Triple(43, 3, 16), run("Евангелие от Иоанна, 3 глава, 16 стих.").single().triple())
        assertEquals(Triple(43, 1, 6), run("Иоанна, 1 глава, 6 стих.").single().triple())
    }
}
