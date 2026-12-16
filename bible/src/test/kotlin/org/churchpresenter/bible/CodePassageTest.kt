package org.churchpresenter.bible

import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * Two translations lined up by their codes, the way SoftProjector's matched Bibles are built: a verse
 * joined in one is two rows there, a verse cut at a different word is split into pieces with a
 * fourth verse digit, and one code can be printed under two numbers. Issue #1210.
 *
 * The modules are made up: placeholder words in the shapes those Bibles have.
 */
class CodePassageTest {

    private lateinit var dir: File

    @BeforeTest
    fun createDir() {
        dir = Files.createTempDirectory("cp-code-passage").toFile()
    }

    @AfterTest
    fun deleteDir() {
        dir.deleteRecursively()
    }

    private fun load(name: String, rows: String): Bible {
        val file = File(dir, "$name.spb")
        file.writeText(
            "##Title: $name\n9 1 Samuel 31\n44 Acts 28\n47 2 Corinthians 13\n66 Revelation 22\n-----\n" +
                rows.trimIndent().replace(" | ", "\t") + "\n",
            Charsets.UTF_8,
        )
        return Bible().also { it.loadFromSpb(file.absolutePath) }
    }

    /** The reporter's two test modules, and SoftProjector's way of keeping pieces. */
    private val ukrainian by lazy {
        load(
            "ua",
            """
            B044C019V039 | 44 | 19 | 39 | UA-39
            B044C019V040 | 44 | 19 | 40 | UA-A
            B044C019V041 | 44 | 19 | 40 | UA-B
            B047C010V004 | 47 | 10 | 4 | UA-4
            B047C010V005 | 47 | 10 | 4 | UA-4b
            B047C010V0050 | 47 | 10 | 5 | UA-5
            B009C020V042 | 9 | 20 | 42 | UA-42
            B009C020V0420 | 9 | 21 | 1 | UA-21:1
            B009C021V001 | 9 | 21 | 2 | UA-21:2
            B066C012V017 | 66 | 12 | 17 | UA-12:17
            B066C013V001 | 66 | 12 | 18 | UA-12:18
            B066C013V001 | 66 | 13 | 1 | UA-13:1
            """,
        )
    }

    private val english by lazy {
        load(
            "en",
            """
            B044C019V039 | 44 | 19 | 39 | EN-39
            B044C019V040 | 44 | 19 | 40 | EN-A
            B044C019V041 | 44 | 19 | 41 | EN-B
            B047C010V004 | 47 | 10 | 4 | EN-4
            B047C010V005 | 47 | 10 | 5 | EN-5a
            B047C010V0050 | 47 | 10 | 5 | EN-5b
            B009C020V042 | 9 | 20 | 42 | EN-42a
            B009C020V0420 | 9 | 20 | 42 | EN-42b
            B009C021V001 | 9 | 21 | 1 | EN-21:1
            B066C012V017 | 66 | 12 | 17 | EN-12:17
            B066C013V001 | 66 | 13 | 1 | EN-13:1
            """,
        )
    }

    /** A Bible with no pieces, as SoftProjector's NKJV is. */
    private val plain by lazy {
        load(
            "plain",
            """
            B047C010V004 | 47 | 10 | 4 | P-4
            B047C010V005 | 47 | 10 | 5 | P-5
            B009C020V042 | 9 | 20 | 42 | P-42
            B009C021V009 | 9 | 21 | 2 | P-other
            """,
        )
    }

    private fun Bible.passageFor(from: Bible, book: Int, chapter: Int, verse: Int): CodePassage =
        assertNotNull(getPassageByCodeIds(from.getCodeIds(book, chapter, verse)))

    @Test
    fun `a verse joined in the first translation shows both verses of the second`() {
        val passage = english.passageFor(ukrainian, 44, 19, 40)

        assertEquals("EN-A EN-B", passage.verseText)
        assertEquals(19, passage.displayChapter)
        assertEquals(40, passage.displayVerse)
        assertEquals("40-41", passage.verseRange, "Acts 19:40-41, in the English numbering")
    }

    @Test
    fun `each verse of the second shows its own part of the joined verse`() {
        val forty = ukrainian.passageFor(english, 44, 19, 40)
        val fortyOne = ukrainian.passageFor(english, 44, 19, 41)

        assertEquals("UA-A", forty.verseText)
        assertEquals("UA-B", fortyOne.verseText)
        assertEquals(40, fortyOne.displayVerse, "both parts are the Ukrainian 19:40")
        assertEquals("", fortyOne.verseRange)
    }

    @Test
    fun `a verse both number alike is matched one to one`() {
        assertEquals("EN-39", english.passageFor(ukrainian, 44, 19, 39).verseText)
        assertEquals("UA-39", ukrainian.passageFor(english, 44, 19, 39).verseText)
    }

    @Test
    fun `a piece row loads and is part of its printed verse`() {
        assertEquals("5. EN-5a EN-5b", english.getChapter(47, 10).verses.last())
        assertEquals("UA-5", ukrainian.getVerseDetails(47, 10, 5)?.second)
    }

    @Test
    fun `pieces line up where both translations carry them`() {
        val four = english.passageFor(ukrainian, 47, 10, 4)
        assertEquals("EN-4 EN-5a", four.verseText, "Ukrainian 10:4 ends with the start of English 10:5")
        assertEquals("4-5", four.verseRange)

        assertEquals("EN-5b", english.passageFor(ukrainian, 47, 10, 5).verseText)

        val five = ukrainian.passageFor(english, 47, 10, 5)
        assertEquals("UA-4b UA-5", five.verseText)
        assertEquals(4, five.displayVerse)
        assertEquals("4-5", five.verseRange)
    }

    @Test
    fun `a piece the other translation lacks falls back to its whole verse`() {
        assertEquals("P-5", plain.passageFor(ukrainian, 47, 10, 5).verseText)
        assertEquals("P-42", plain.passageFor(ukrainian, 9, 21, 1).verseText)
    }

    @Test
    fun `a whole verse brings every piece of it the other translation keeps`() {
        val five = ukrainian.passageFor(plain, 47, 10, 5)

        assertEquals("UA-4b UA-5", five.verseText, "the end of Ukrainian 10:4 and 10:5")
        assertEquals("4-5", five.verseRange)
    }

    @Test
    fun `a verse reached by two codes is shown once`() {
        val codes = ukrainian.getCodeIds(47, 10, 4) + ukrainian.getCodeIds(47, 10, 5)
        val passage = assertNotNull(plain.getPassageByCodeIds(codes))

        assertEquals("P-4 P-5", passage.verseText)
        assertEquals("4-5", passage.verseRange)
    }

    @Test
    fun `a passage that runs into the next chapter is written with both chapters`() {
        val passage = ukrainian.passageFor(english, 9, 20, 42)

        assertEquals("UA-42 UA-21:1", passage.verseText)
        assertEquals(20, passage.displayChapter)
        assertEquals("42-21:1", passage.verseRange)
    }

    @Test
    fun `a code printed under two numbers brings both rows`() {
        val passage = ukrainian.passageFor(english, 66, 13, 1)

        assertEquals("UA-12:18 UA-13:1", passage.verseText)
        assertEquals(12, passage.displayChapter)
        assertEquals("18-13:1", passage.verseRange)
        assertEquals("EN-13:1", english.passageFor(ukrainian, 66, 12, 18).verseText)
    }

    @Test
    fun `a code the module does not have is found by its numbers`() {
        // The plain module prints 21:2 under another code; asked for 21:2's code, it is still found.
        assertEquals("P-other", assertNotNull(plain.getPassageByCodeIds(listOf("B009C021V002"))).verseText)
        assertNull(plain.getPassageByCodeIds(listOf("B047C010V099")), "no such code and no such verse")
        assertNull(plain.getPassageByCodeIds(listOf("Genesis 1:1")), "not a code")
    }

    @Test
    fun `a verse that is not there has no codes and no passage`() {
        assertEquals(emptyList(), english.getCodeIds(44, 19, 99))
        assertNull(english.getPassageByCodeIds(emptyList()))
    }

    @Test
    fun `a piece code reads as the verse it is a piece of`() {
        assertEquals(Triple(47, 10, 5), english.parseVerseCode("B047C010V0050"))
    }

    @Test
    fun `a range is written the way a reference prints it`() {
        assertEquals("", printedRange(listOf(19 to 40)))
        assertEquals("3,5", printedRange(listOf(1 to 3, 1 to 5)))
        assertEquals("40-41", printedRange(listOf(19 to 40, 19 to 41)))
        assertEquals("42-21:1", printedRange(listOf(20 to 42, 21 to 1)))
    }
}
