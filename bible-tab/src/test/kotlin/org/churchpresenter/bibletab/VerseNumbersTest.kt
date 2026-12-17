package org.churchpresenter.bibletab

import kotlin.test.Test
import kotlin.test.assertEquals

class VerseNumbersTest {

    @Test
    fun `every digit has its superscript, in numbers of any length`() {
        assertEquals("⁰¹²³⁴⁵⁶⁷⁸⁹", (0..9).joinToString("") { superscriptNumber(it) })
        assertEquals("¹⁷⁶", superscriptNumber(176))
    }

    @Test
    fun `a verse leads with its number and a space`() {
        assertEquals("¹⁶ For God so loved the world", numberedVerse(16, "For God so loved the world"))
    }
}
