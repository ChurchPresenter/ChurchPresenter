package org.churchpresenter.app.churchpresenter.remote

import org.churchpresenter.settings.BibleSettings
import org.churchpresenter.settings.BibleTranslationSettings
import kotlin.test.Test
import kotlin.test.assertEquals

class BibleStackTest {

    private val styled = BibleTranslationSettings(fileName = "kjv.spb", textFontSize = 90)
    private val stack = BibleSettings(translations = listOf(styled, BibleTranslationSettings("rst.spb")))

    private fun BibleSettings.names() = translationList().map { it.fileName }

    @Test
    fun `an order keeps each translation's look, and one new to the stack starts from the defaults`() {
        val ordered = stack.orderedAs(listOf("ukr.spb", "kjv.spb"))
        assertEquals(listOf("ukr.spb", "kjv.spb"), ordered.names())
        assertEquals(90, ordered.translationList()[1].textFontSize)
        assertEquals(BibleTranslationSettings(fileName = "ukr.spb"), ordered.translationList()[0])
        assertEquals(stack, stack.orderedAs(emptyList()))
    }

    @Test
    fun `the stack turns either way and swaps its top two, and one translation stays as it is`() {
        val three = stack.orderedAs(listOf("a", "b", "c"))
        assertEquals(listOf("b", "c", "a"), three.cycled(forward = true).names())
        assertEquals(listOf("c", "a", "b"), three.cycled(forward = false).names())
        assertEquals(listOf("b", "a", "c"), three.topTwoSwapped().names())
        val one = stack.orderedAs(listOf("kjv.spb"))
        assertEquals(one, one.cycled(forward = true))
        assertEquals(one, one.topTwoSwapped())
    }
}
