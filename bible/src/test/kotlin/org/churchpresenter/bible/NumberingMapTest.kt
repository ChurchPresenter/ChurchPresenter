package org.churchpresenter.bible

import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * A Bible numbered in another tradition, whose codes are just its printed numbers, lined up with the
 * KJV through the TVTMS map. The modules are made up, in the shape of a Synodal-numbered Bible
 * converted from XML: Acts 19 ends at verse 40, 2 Corinthians 13 at verse 13. Issue #1210.
 */
class NumberingMapTest {

    private lateinit var dir: File

    @BeforeTest
    fun createDir() {
        dir = Files.createTempDirectory("cp-numbering-map").toFile()
    }

    @AfterTest
    fun deleteDir() {
        dir.deleteRecursively()
    }

    private fun load(name: String, rows: String): Bible {
        val file = File(dir, "$name.spb")
        file.writeText(
            "##Title: $name\n19 Psalms 150\n44 Acts 28\n47 2 Corinthians 13\n-----\n" +
                rows.trimIndent().replace(" | ", "\t") + "\n",
            Charsets.UTF_8,
        )
        return Bible().also { it.loadFromSpb(file.absolutePath) }
    }

    private fun code(book: Int, chapter: Int, verse: Int) = VersePlace(book, chapter, verse).code

    /** A verse's codes without the piece codes that follow a whole verse (see getCodeIds). */
    private fun Bible.wholeCodes(book: Int, chapter: Int, verse: Int) =
        getCodeIds(book, chapter, verse).filter { it.length == WHOLE_CODE_LENGTH }

    /** Codes as printed, the way the app's converter writes them. */
    private fun rows(vararg places: Triple<Int, Int, Int>) = places.joinToString("\n") { (b, c, v) ->
        "${code(b, c, v)} | $b | $c | $v | V$c:$v"
    }

    private val synodal by lazy {
        load(
            "synodal",
            rows(
                Triple(44, 19, 39),
                Triple(44, 19, 40),
                Triple(47, 13, 11),
                Triple(47, 13, 12),
                Triple(47, 13, 13),
            ),
        )
    }

    private val english by lazy {
        load(
            "english",
            rows(
                Triple(44, 19, 39),
                Triple(44, 19, 40),
                Triple(44, 19, 41),
                Triple(47, 13, 11),
                Triple(47, 13, 12),
                Triple(47, 13, 13),
                Triple(47, 13, 14),
            ),
        )
    }

    @Test
    fun `a verse joined in this numbering holds both KJV verses`() {
        assertEquals(listOf(code(44, 19, 40), code(44, 19, 41)), synodal.wholeCodes(44, 19, 40))

        val passage = assertNotNull(english.getPassageByCodeIds(synodal.getCodeIds(44, 19, 40)))
        assertEquals("V19:40 V19:41", passage.verseText)
        assertEquals("40-41", passage.verseRange)
    }

    @Test
    fun `a verse moved by the join is found under its KJV number both ways`() {
        assertEquals("V13:14", english.getPassageByCodeIds(synodal.getCodeIds(47, 13, 13))?.verseText)

        val back = assertNotNull(synodal.getPassageByCodeIds(english.getCodeIds(47, 13, 14)))
        assertEquals("V13:13", back.verseText)
        assertEquals(13, back.displayVerse)
        assertEquals(Triple(47, 13, 14), synodal.getCodeReference(47, 13, 13), "the shared code is the KJV's")
    }

    @Test
    fun `a Bible numbered like the KJV keeps its own codes`() {
        assertEquals(listOf(code(44, 19, 40)), english.wholeCodes(44, 19, 40))
        assertEquals(listOf(code(47, 13, 13)), english.wholeCodes(47, 13, 13))
        assertEquals("V19:39", synodal.getPassageByCodeIds(english.getCodeIds(44, 19, 39))?.verseText)
    }

    @Test
    fun `a Bible with codes of its own is not renumbered`() {
        // Synodal numbering, but its codes already say which KJV verse each row holds.
        val ownCodes = load(
            "own",
            """
            B044C019V040 | 44 | 19 | 40 | first
            B044C019V041 | 44 | 19 | 40 | second
            B047C013V014 | 47 | 13 | 13 | blessing
            """,
        )
        assertEquals(listOf(code(47, 13, 14)), ownCodes.wholeCodes(47, 13, 13))
        assertEquals("V13:14", english.getPassageByCodeIds(ownCodes.getCodeIds(47, 13, 13))?.verseText)
    }

    @Test
    fun `a chapter the converter coded in another numbering keeps those codes`() {
        // Psalm 22 printed, coded as the Hebrew Psalm 23; the rest of the module coded as printed.
        val lxx = load(
            "lxx",
            """
            B019C023V001 | 19 | 22 | 1 | shepherd
            B044C019V040 | 44 | 19 | 40 | joined
            """,
        )
        assertEquals(listOf(code(19, 23, 1)), lxx.wholeCodes(19, 22, 1))
        assertEquals(listOf(code(44, 19, 40), code(44, 19, 41)), lxx.wholeCodes(44, 19, 40))
    }

    // ── Reading the map ─────────────────────────────────────────────────────────

    private class Printed(private val verses: Map<VersePlace, Int>) : PrintedVerses {
        override fun exists(place: VersePlace) = place in verses
        override fun lastVerse(book: Int, chapter: Int) =
            verses.keys.filter { it.book == book && it.chapter == chapter }.maxOfOrNull { it.verse } ?: 0
        override fun words(place: VersePlace) = verses[place] ?: 0
    }

    private val chapter = Printed(
        mapOf(VersePlace(1, 1, 1) to 5, VersePlace(1, 1, 2) to 12, VersePlace(1, 1, 3) to 4),
    )

    private fun holds(test: String) = assertNotNull(NumberingMap.parseTest(test), test)(chapter)

    @Test
    fun `verse tests read the printed verses`() {
        assertTrue(holds("1.1:2=Exist"))
        assertFalse(holds("1.1:4=Exist"))
        assertTrue(holds("1.1:3=Last"))
        assertFalse(holds("1.1:2=Last"))
        assertTrue(holds("1.1:4=NotExist"), "absent after a verse that is there")
        assertFalse(holds("1.1:5=NotExist"), "the chapter had already ended")
        assertFalse(holds("1.1:2=NotExist"))
        assertTrue(holds("1.2:1=NotExist"), "a first verse needs nothing before it")
    }

    @Test
    fun `a module has no subverses and no text before a psalm's first verse`() {
        assertFalse(holds("1.1:2.1=Exist"))
        assertTrue(holds("1.1:2.2=NotExist"))
        assertTrue(holds("1.1:2.0=Exist"), "subverse 0 is the verse itself")
        assertFalse(holds("1.1:TextBeforeV1=Exist"))
        assertTrue(holds("1.1:TextBeforeV1=NotExist"))
    }

    @Test
    fun `comparisons count words, added and multiplied`() {
        assertTrue(holds("1.1:2>1.1:1"))
        assertTrue(holds("1.1:1<1.1:2"))
        assertTrue(holds("1.1:1*3>1.1:2"))
        assertTrue(holds("1.1:2<1.1:1*3"))
        assertTrue(holds("1.1:2<1.1:1+1.1:3*2"))
        assertTrue(holds("1.1:2>1.1:1.0"))
    }

    @Test
    fun `a test that is not one of the forms is not read`() {
        assertNull(NumberingMap.parseTest("whatever"))
        assertNull(NumberingMap.parseTest("1.1:x<1.1:2"))
        assertNull(NumberingMap.parseTest("1.1:2<1.1:y"))
    }

    @Test
    fun `the map is read in order, and a line it cannot read is left out`() {
        val rules = NumberingMap.parse(
            """
            # a comment
            44 19:40 | 44.19:41=Last | 19:40
            44 19:40 | 44.19:40=Last | 19:40 19:41
            44 19:41 | nonsense | 19:41
            44 19:42 | 44.19:42=Exist | 2.1:1
            not a line
            """.trimIndent(),
        )

        val acts = assertNotNull(rules[VersePlace(44, 19, 40)])
        assertEquals(
            listOf(listOf(VersePlace(44, 19, 40)), listOf(VersePlace(44, 19, 40), VersePlace(44, 19, 41))),
            acts.map { it.targets },
        )
        assertNull(rules[VersePlace(44, 19, 41)])
        assertEquals(listOf(VersePlace(2, 1, 1)), rules[VersePlace(44, 19, 42)]?.single()?.targets)
    }

    @Test
    fun `the shipped map has the rules the reporter's verses need`() {
        val acts = assertNotNull(NumberingMap.rules[VersePlace(44, 19, 40)])
        assertTrue(acts.any { it.targets == listOf(VersePlace(44, 19, 40), VersePlace(44, 19, 41)) })
    }

    /** A rule giving [verse] of Genesis 1 when every one of [tests] holds. */
    private fun rule(verse: Int, vararg tests: String) =
        NumberingRule(tests.map { assertNotNull(NumberingMap.parseTest(it)) }, listOf(VersePlace(1, 1, verse)))

    @Test
    fun `a rule's tests are read against the module's own chapters`() {
        fun row(verse: Int, text: String) = BibleVerse(code(1, 1, verse), 1, 1, verse, text)
        val chapters = mapOf(chapterKey(1, 1) to listOf(row(1, "one two three"), row(2, "four"), row(3, "")))
        val rules = mapOf(
            VersePlace(1, 1, 1) to listOf(rule(6, "1.1:1<1.1:2"), rule(5, "1.1:1>1.1:2")),
            VersePlace(1, 1, 2) to listOf(rule(6, "1.1:1<1.1:2")),
            VersePlace(1, 1, 3) to listOf(rule(7, "1.1:3=NotExist", "1.1:3=Last")),
            VersePlace(1, 2, 1) to listOf(rule(8, "1.2:9=Last")),
        )

        val codes = numberedCodes(chapters, rules).entries.associate { it.key.verseNumber to it.value }

        assertEquals(mapOf(1 to listOf(code(1, 1, 5)), 3 to listOf(code(1, 1, 7))), codes)
    }

    @Test
    fun `a map line with a place it cannot read is left out`() {
        assertTrue(NumberingMap.parse("44 19:40 | 44.19:40=Last | 19:x").isEmpty())
        assertTrue(NumberingMap.parse("44 x:40 | 44.19:40=Last | 19:40").isEmpty())
        assertTrue(NumberingMap.parse("44 19:40 | 44.19:40=Last").isEmpty())
    }

    @Test
    fun `a Bible holds a code whole, by a piece, or not at all`() {
        val pieces = load(
            "pieces",
            """
            B047C010V004 | 47 | 10 | 4 | four
            B047C010V0050 | 47 | 10 | 5 | rest
            """,
        )
        assertTrue(pieces.holdsCode(47, 10, 4))
        assertTrue(pieces.holdsCode(47, 10, 5), "by its piece")
        assertFalse(pieces.holdsCode(47, 10, 6))
    }

    @Test
    fun `an empty module has nothing to renumber`() {
        assertTrue(numberedCodes(emptyMap()).isEmpty())
    }

    private companion object {
        const val WHOLE_CODE_LENGTH = 12
    }
}
