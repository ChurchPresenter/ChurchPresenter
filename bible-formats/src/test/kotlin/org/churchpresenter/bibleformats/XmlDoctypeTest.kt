package org.churchpresenter.bibleformats

import org.xml.sax.SAXException
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class XmlDoctypeTest {

    private val temp: File = Files.createTempDirectory("bible-doctype-test").toFile()
    private val note = File(temp, "note.txt").apply { writeText("outside") }
    private val dtd = File(temp, "book.dtd").apply { writeText("<!ENTITY extra 'outside'>") }
    private val missingDtd = File(temp, "missing.dtd")

    @AfterTest
    fun cleanUp() {
        temp.deleteRecursively()
    }

    private fun linkedEntity(root: String) = """<!DOCTYPE $root [<!ENTITY extra SYSTEM "${note.toURI()}">]>"""

    private fun linkedDtd(root: String, file: File = dtd) = """<!DOCTYPE $root SYSTEM "${file.toURI()}">"""

    private fun parameterEntity(root: String) =
        """<!DOCTYPE $root [<!ENTITY % shared SYSTEM "${dtd.toURI()}"> %shared;]>"""

    private fun internalEntity(root: String) = """<!DOCTYPE $root [<!ENTITY extra "light">]>"""

    private fun nestedEntities(root: String): String {
        val levels = (1..9).joinToString("") { level ->
            "<!ENTITY e$level \"${"&e${level - 1};".repeat(10)}\">"
        }
        return """<!DOCTYPE $root [<!ENTITY e0 "x">$levels<!ENTITY extra "&e9;">]>"""
    }

    private fun write(name: String, xml: String): File = File(temp, name).apply { writeText(xml) }

    private fun zefaniaVerse(doctype: String): String {
        val file = write(
            "zefania.xml",
            """$doctype<XMLBIBLE biblename="Test"><BIBLEBOOK bnumber="1" bname="Genesis"><CHAPTER cnumber="1">
               <VERS vnumber="1">Let there be &extra;</VERS></CHAPTER></BIBLEBOOK></XMLBIBLE>""",
        )
        return XmlToSpbConverter.parse(file).books.single().chapters.single().verses.single().text.trim()
    }

    private fun usfxVerse(doctype: String): String {
        val file = write(
            "bible.usfx",
            """$doctype<usfx><book id="GEN"><c id="1"/><v id="1"/>Let there be &extra;<ve/></book></usfx>""",
        )
        val bible = UsfxToSpbConverter.parse(file, null, name = "Test", language = "ENG")
        return bible.books.single().chapters.single().verses.single().text.trim()
    }

    private fun bookName(doctype: String): String {
        val file = write(
            "BookNames.xml",
            """$doctype<BookNames><book code="GEN" short="Genesis"/><note>&extra;</note></BookNames>""",
        )
        return UsfxToSpbConverter.parseBookNames(file).getValue("GEN")
    }

    @Test
    fun `Zefania keeps only the text in the file itself`() {
        assertEquals("Let there be", zefaniaVerse(linkedEntity("XMLBIBLE")))
        assertEquals("Let there be", zefaniaVerse(linkedDtd("XMLBIBLE")))
        assertFailsWith<SAXException> { zefaniaVerse(parameterEntity("XMLBIBLE")) }
    }

    @Test
    fun `Zefania reads a file with a DOCTYPE`() {
        assertEquals("Let there be light", zefaniaVerse(internalEntity("XMLBIBLE")))
        assertEquals("Let there be", zefaniaVerse(linkedDtd("XMLBIBLE", missingDtd)))
    }

    @Test
    fun `Zefania rejects deeply nested entities`() {
        assertFailsWith<SAXException> { zefaniaVerse(nestedEntities("XMLBIBLE")) }
    }

    @Test
    fun `USFX keeps only the text in the file itself`() {
        assertEquals("Let there be", usfxVerse(linkedEntity("usfx")))
        assertEquals("Let there be", usfxVerse(linkedDtd("usfx")))
        assertFailsWith<SAXException> { usfxVerse(parameterEntity("usfx")) }
    }

    @Test
    fun `USFX reads a file with a DOCTYPE`() {
        assertEquals("Let there be light", usfxVerse(internalEntity("usfx")))
        assertEquals("Let there be", usfxVerse(linkedDtd("usfx", missingDtd)))
    }

    @Test
    fun `USFX rejects deeply nested entities`() {
        assertFailsWith<SAXException> { usfxVerse(nestedEntities("usfx")) }
    }

    @Test
    fun `book names load from a file with a DOCTYPE`() {
        assertEquals("Genesis", bookName(linkedDtd("BookNames", missingDtd)))
        assertEquals("Genesis", bookName(linkedEntity("BookNames")))
        assertFailsWith<SAXException> { bookName(parameterEntity("BookNames")) }
        assertFailsWith<SAXException> { bookName(nestedEntities("BookNames")) }
    }
}
