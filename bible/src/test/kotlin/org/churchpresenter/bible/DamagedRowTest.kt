package org.churchpresenter.bible

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Reading every row whose id is damaged, with its words. */
class DamagedRowTest {

    private val file = """
        ##Title: Test
        1 Genesis 50
        -----
        B001C001V001 1 1 1 In the beginning.
        B001C001V04 1 1 4 And God saw the light.
        B001C001V005 1 1 5 And God called the light Day.
        B047C010V05	47	10	5	Casting down imaginations,
        B047C010V0050	47	10	5	a piece of verse 5, which is not damage
        B002C0150V001 2 15 1
        B003C001V01 3 1 1   Padded words   
        not a verse row
    """.trimIndent().lines()

    @Test
    fun `every damaged row is read with its place and its words`() {
        val rows = readDamagedRows(file.asSequence())

        assertEquals(4, rows.size)
        assertEquals(
            DamagedRow(5, "B001C001V04", 1, 1, 4, "And God saw the light."),
            rows[0],
        )
        assertEquals(DamagedRow(7, "B047C010V05", 47, 10, 5, "Casting down imaginations,"), rows[1])
    }

    @Test
    fun `a damaged row with no words has empty text, and padding is trimmed`() {
        val rows = readDamagedRows(file.asSequence())

        assertEquals("", rows[2].text)
        assertEquals("B002C0150V001", rows[2].verseId)
        assertEquals("Padded words", rows[3].text)
    }

    @Test
    fun `well formed rows, headers and other lines are not damaged`() {
        val clean = file.filter { "V04 " !in it && "V05\t" !in it && "C0150" !in it && "V01 " !in it }
        assertTrue(readDamagedRows(clean.asSequence()).isEmpty())
    }

    @Test
    fun `a book or chapter a digit off is damaged, a piece of a verse is not`() {
        val rows = readDamagedRows(
            sequenceOf(
                "B47C001V001 47 1 1 A",
                "B047C01V001 47 1 1 B",
                "B047C001V0010 47 1 1 C",
                "B047C001V00100 47 1 1 D",
            ),
        )
        assertEquals(listOf("B47C001V001", "B047C01V001", "B047C001V00100"), rows.map { it.verseId })
    }

    @Test
    fun `the full list agrees with the report's count`() {
        assertEquals(checkSpbRows(file.asSequence()).total, readDamagedRows(file.asSequence()).size)
    }
}
