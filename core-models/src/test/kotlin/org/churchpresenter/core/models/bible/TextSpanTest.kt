package org.churchpresenter.core.models.bible

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class TextSpanTest {

    @Test fun `text without brackets has no pairs and is left alone`() {
        assertEquals(emptyList(), bracketPairs("In the beginning"))
        assertEquals("In the beginning" to emptyList(), unbracket("In the beginning"))
    }

    @Test fun `each pair is found in order`() {
        assertEquals(listOf(0 to 4, 10 to 14), bracketPairs("[это] and [сие] ok"))
    }

    @Test fun `unbracket takes the brackets out and says where the words now sit`() {
        val (plain, spans) = unbracket("God [is] love, [and] light")

        assertEquals("God is love, and light", plain)
        assertEquals(listOf(TextSpan(4, 6), TextSpan(13, 16)), spans)
        assertEquals(listOf("is", "and"), spans.map { plain.substring(it.start, it.end) })
    }

    @Test fun `a phrase of several words is one span`() {
        val (plain, spans) = unbracket("[говорила она] сына")

        assertEquals("говорила она сына", plain)
        assertEquals(listOf(TextSpan(0, 12)), spans)
    }

    @Test fun `empty brackets are dropped without a span`() {
        assertEquals("ab" to emptyList(), unbracket("a[]b"))
    }

    @Test fun `an unmatched bracket stays as written`() {
        assertEquals("a [b c" to emptyList(), unbracket("a [b c"))
        assertEquals("a b] c" to emptyList(), unbracket("a b] c"))
    }

    @Test fun `a bracket opened inside another is text, the inner pair is markup`() {
        val (plain, spans) = unbracket("a [b [c] d")

        assertEquals("a [b c d", plain)
        assertEquals(listOf(TextSpan(5, 6)), spans)
    }

    @Test fun `a verse is resolved once and resolving again keeps it`() {
        val verse = SelectedVerse(verseText = "God [is] love")

        val once = verse.unbracketed()

        assertEquals("God is love", once.verseText)
        assertEquals(listOf(TextSpan(4, 6)), once.italicSpans)
        assertSame(once, once.unbracketed())
    }

    @Test fun `a verse without brackets is returned unchanged`() {
        val verse = SelectedVerse(verseText = "God is love")

        assertSame(verse, verse.unbracketed())
    }
}
