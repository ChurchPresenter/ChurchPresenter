package org.churchpresenter.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

/**
 * The Bible tab's Bibles list: showing a Bible at a place in the stack, which swaps with a Bible
 * already in the stack, replaces the one at the place, or joins the end.
 */
class ShowBibleTranslationAtTest {

    private fun settings(vararg files: String) = AppSettings(
        bibleSettings = BibleSettings().withTranslations(files.map { BibleTranslationSettings(fileName = it) }),
    )

    private fun AppSettings.stack() = bibleSettings.translationList().map { it.fileName }

    @Test
    fun `a Bible already at that place changes nothing`() {
        val start = settings("kjv", "rst")
        assertSame(start, start.showBibleTranslationAt(0, "kjv"))
    }

    @Test
    fun `a blank name or a negative place changes nothing`() {
        val start = settings("kjv", "rst")
        assertSame(start, start.showBibleTranslationAt(0, " "))
        assertSame(start, start.showBibleTranslationAt(-1, "niv"))
    }

    @Test
    fun `a Bible in the stack trades places with the one it is dropped on`() {
        assertEquals(listOf("rst", "kjv"), settings("kjv", "rst").showBibleTranslationAt(0, "rst").stack())
        val after = settings("niv", "rst", "kjv").showBibleTranslationAt(0, "kjv")
        assertEquals(listOf("kjv", "rst", "niv"), after.stack())
    }

    @Test
    fun `a swap across a gap leaves the Bibles between where they were`() {
        assertEquals(
            listOf("c", "b", "a"),
            settings("a", "b", "c").showBibleTranslationAt(0, "c").stack(),
        )
        assertEquals(
            listOf("c", "b", "a"),
            settings("a", "b", "c").showBibleTranslationAt(2, "a").stack(),
        )
    }

    @Test
    fun `a Bible in the stack shown at a place past the end stays where it is`() {
        val start = settings("kjv", "rst")
        assertSame(start, start.showBibleTranslationAt(5, "kjv"))
    }

    @Test
    fun `a Bible not in the stack replaces the one at that place`() {
        assertEquals(listOf("kjv", "niv"), settings("kjv", "rst").showBibleTranslationAt(1, "niv").stack())
    }

    @Test
    fun `a Bible not in the stack joins the end when the place is past it`() {
        assertEquals(listOf("kjv", "niv"), settings("kjv").showBibleTranslationAt(1, "niv").stack())
    }

    @Test
    fun `the swap button exchanges the first two`() {
        assertEquals(listOf("rst", "kjv", "niv"), settings("kjv", "rst", "niv").swapBibleTranslations().stack())
    }

    @Test
    fun `the bundled Bible is added with its folder`() {
        val after = AppSettings().withBundledBible("/bibles", "kjv.spb")
        assertEquals("/bibles", after.bibleSettings.storageDirectory)
        assertEquals(listOf("kjv.spb"), after.stack())
    }
}
