package org.churchpresenter.server

import org.churchpresenter.core.models.bible.SelectedVerse
import org.w3c.dom.Element
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals

class BibleXmlTest {

    private val names = listOf(
        "Reference", "Scripture", "BibleVersion", "BibleCopyright", "BookName", "BookTitle",
        "BookAbbreviation", "ChapterNumber", "VerseNumber",
    )

    private val john = SelectedVerse(
        bibleAbbreviation = "KJV",
        bookName = "John",
        chapter = 3,
        verseNumber = 16,
        verseText = "For God so loved the world",
    )

    private fun fields(texts: List<LiveBibleText>): Map<String, String> {
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(bibleXml(texts).byteInputStream(Charsets.UTF_8))
        assertEquals("BibleShowData", document.documentElement.tagName)
        val children = document.documentElement.childNodes
        return (0 until children.length).mapNotNull { children.item(it) as? Element }
            .associate { it.tagName to it.textContent }
    }

    @Test
    fun `before any verse every field is there and empty`() {
        val fields = fields(emptyList())

        assertEquals(names + names.map { "${it}2" }, fields.keys.toList())
        assertEquals(setOf(""), fields.values.toSet())
    }

    @Test
    fun `one translation fills the first set and leaves the second empty`() {
        val fields = fields(listOf(LiveBibleText(john, bookAbbreviation = "Jn", copyright = "public domain")))

        assertEquals(
            listOf(
                "John 3:16", "For God so loved the world", "KJV", "public domain", "John", "John", "Jn", "3", "16",
            ),
            names.map(fields::getValue),
        )
        assertEquals(setOf(""), names.map { fields.getValue("${it}2") }.toSet())
    }

    @Test
    fun `a second translation has its own fields, and a third is left out`() {
        val second = john.copy(bibleAbbreviation = "RST", bookName = "Иоанна", verseText = "Ибо так возлюбил")
        val third = john.copy(bibleAbbreviation = "NIV")

        val fields = fields(listOf(john, second, third).map { LiveBibleText(it) })

        assertEquals("John 3:16", fields["Reference"])
        assertEquals("Иоанна 3:16", fields["Reference2"])
        assertEquals("Ибо так возлюбил", fields["Scripture2"])
        assertEquals("RST", fields["BibleVersion2"])
        assertEquals(names.size * 2, fields.size)
    }

    @Test
    fun `a passage gives its range, with its verse numbers in ordinary digits`() {
        val passage = john.copy(verseRange = "16-17", verseText = "¹⁶ For God so loved ¹⁷ For God sent not")

        val fields = fields(listOf(LiveBibleText(passage)))

        assertEquals("John 3:16-17", fields["Reference"])
        assertEquals("16-17", fields["VerseNumber"])
        assertEquals("16 For God so loved 17 For God sent not", fields["Scripture"])
    }

    @Test
    fun `markup and control characters in the text keep the XML well formed`() {
        val text = "Grace & <peace> \"to\" you\u0001\nand mercy"

        val fields = fields(listOf(LiveBibleText(john.copy(verseText = text))))

        assertEquals("Grace & <peace> \"to\" you\nand mercy", fields["Scripture"])
    }
}
