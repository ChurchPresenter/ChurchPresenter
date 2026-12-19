package org.churchpresenter.converter.bible

import org.churchpresenter.bibleformats.XmlToSpbConverter
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.sql.DriverManager
import java.util.zip.Deflater
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** An EasyWorship `.ewb` written here byte for byte as EasyWorship lays one out, then read back. */
class EasyWorshipBibleTest {

    private val dir: File = Files.createTempDirectory("ewb-test").toFile()

    @AfterTest
    fun cleanUp() {
        dir.deleteRecursively()
    }

    /** One verse: its chapter and number, and its text. */
    private data class V(val chapter: Int, val verse: Int, val text: String)

    private fun ewb(
        key: Long = 0,
        books: Map<Int, Pair<String, List<V>>>,
        copyright: String? = null,
        licence: String = "{\\rtf1\\ansi Used by permission.}",
        header: Boolean = true,
    ): File {
        val file = File(dir, "test.ewb")
        DriverManager.getConnection("jdbc:sqlite:${file.absolutePath}").use { db ->
            db.createStatement().use { st ->
                st.execute(
                    "CREATE TABLE header (rowid INTEGER PRIMARY KEY, id INT8, key INT8, name TEXT, " +
                        "abbrev_name TEXT, lang_code TEXT, plugin_version INT8, format_version INT8, " +
                        "copyright TEXT NULL, license TEXT NULL)",
                )
                st.execute(
                    "CREATE TABLE books (rowid INTEGER PRIMARY KEY, name TEXT, " +
                        "abbrev_name TEXT, verse_info BLOB)",
                )
                st.execute("CREATE TABLE streams (rowid INTEGER PRIMARY KEY, stream BLOB)")
            }
            if (header) {
                val insert = "INSERT INTO header VALUES (1, 1, ?, 'Test Version', 'TV', 'EN', 1, 1, ?, ?)"
                db.prepareStatement(insert).use {
                    it.setLong(1, key)
                    it.setString(2, copyright)
                    it.setString(3, licence)
                    it.executeUpdate()
                }
            }
            books.forEach { (number, book) ->
                val (index, text) = encode(number, book.second)
                db.prepareStatement("INSERT INTO books VALUES (?, ?, '', ?)").use {
                    it.setInt(1, number)
                    it.setString(2, book.first)
                    it.setBytes(3, index)
                    it.executeUpdate()
                }
                db.prepareStatement("INSERT INTO streams VALUES (?, ?)").use {
                    it.setInt(1, number)
                    it.setBytes(2, deflate(text))
                    it.executeUpdate()
                }
            }
        }
        return file
    }

    private fun encode(book: Int, verses: List<V>): Pair<ByteArray, String> {
        val text = StringBuilder("-S")
        val index = ByteBuffer.allocate(verses.size * 8).order(ByteOrder.LITTLE_ENDIAN)
        var at = 0
        verses.forEach { v ->
            val piece = v.text + " "
            val length = piece.codePointCount(0, piece.length)
            index.putInt((at shl 10) or length)
            index.putInt((0xA6 shl 24) or (book shl 18) or (v.chapter shl 10) or (v.verse shl 2))
            text.append(piece)
            at += length
        }
        return index.array() to text.toString()
    }

    private fun deflate(text: String): ByteArray {
        val deflater = Deflater()
        deflater.setInput(text.toByteArray(Charsets.UTF_8))
        deflater.finish()
        val out = ByteArrayOutputStream()
        val chunk = ByteArray(1024)
        while (!deflater.finished()) out.write(chunk, 0, deflater.deflate(chunk))
        deflater.end()
        return out.toByteArray()
    }

    @Test
    fun `every verse is read into its book, chapter and number`() {
        val bible = EasyWorshipBible.parse(
            ewb(
                books = mapOf(
                    19 to (
                        "Psalm" to listOf(
                            V(23, 1, "The Lord is my shepherd—I lack nothing."),
                            V(23, 2, "Green pastures."),
                        )
                        ),
                    43 to ("John" to listOf(V(3, 16, "For God so loved the world."), V(21, 25, "The end."))),
                ),
            ),
        )
        assertEquals("Test Version", bible.name)
        assertEquals("en", bible.language)
        assertEquals("Used by permission.", bible.rights)
        assertEquals(listOf(19, 43), bible.books.map { it.number })
        val psalm23 = bible.books[0].chapters.single()
        assertEquals(23, psalm23.number)
        assertEquals(
            listOf("The Lord is my shepherd—I lack nothing.", "Green pastures."),
            psalm23.verses.map { it.text },
        )
        assertEquals(listOf(3, 21), bible.books[1].chapters.map { it.number })
        assertEquals(16, bible.books[1].chapters[0].verses.single().number)
    }

    @Test
    fun `a book past the sixty-third keeps its own number`() {
        val bible = EasyWorshipBible.parse(ewb(books = mapOf(66 to ("Revelation" to listOf(V(22, 21, "Amen."))))))
        assertEquals(66, bible.books.single().number)
        assertEquals("Amen.", bible.books.single().chapters.single().verses.single().text)
    }

    @Test
    fun `it is written out as an spb any reader can align`() {
        val source = ewb(books = mapOf(43 to ("John" to listOf(V(3, 16, "For God so loved the world.")))))
        val out = File(dir, "out.spb")
        EasyWorshipBible.convertAny(source, out)
        val lines = out.readLines()
        assertTrue("##Title:\tTest Version" in lines)
        val verse = lines.firstOrNull { it.startsWith("B043C003V016\t") }.orEmpty()
        assertTrue(verse.endsWith("For God so loved the world."), lines.toString())
    }

    @Test
    fun `an encrypted bible is refused with a reason`() {
        val error = assertFailsWith<IllegalArgumentException> {
            EasyWorshipBible.parse(ewb(key = 42, books = mapOf(43 to ("John" to listOf(V(1, 1, "In the beginning."))))))
        }
        assertTrue("encrypted" in error.message.orEmpty())
    }

    @Test
    fun `an xml bible still goes the xml way`() {
        val xml = File(dir, "kjv.xml")
        xml.writeText(
            "<XMLBIBLE biblename=\"KJV\"><BIBLEBOOK bnumber=\"1\" bname=\"Genesis\"><CHAPTER cnumber=\"1\">" +
                "<VERS vnumber=\"1\">In the beginning.</VERS></CHAPTER></BIBLEBOOK></XMLBIBLE>",
        )
        assertEquals(XmlToSpbConverter.parse(xml).books.size, EasyWorshipBible.parseAny(xml).books.size)
    }

    @Test
    fun `the copyright line is preferred, and a plain licence is kept as one line`() {
        val book = mapOf(43 to ("John" to listOf(V(1, 1, "In the beginning."))))
        assertEquals("© Someone", EasyWorshipBible.parse(ewb(books = book, copyright = " © Someone ")).rights)
        dir.listFiles()?.forEach { it.delete() }
        val plain = ewb(books = book, licence = "Line one\n\n Line two")
        assertEquals("Line one Line two", EasyWorshipBible.parse(plain).rights)
    }

    @Test
    fun `a book with no verses is left out, and a bible with none is refused`() {
        val bible = EasyWorshipBible.parse(
            ewb(
                books = mapOf(
                    40 to ("Matthew" to emptyList()),
                    43 to ("John" to listOf(V(1, 1, "In the beginning."))),
                ),
            ),
        )
        assertEquals(listOf(43), bible.books.map { it.number })
        dir.listFiles()?.forEach { it.delete() }
        val empty = ewb(books = mapOf(40 to ("Matthew" to emptyList())))
        assertFailsWith<IllegalArgumentException> { EasyWorshipBible.parse(empty) }
    }

    @Test
    fun `a file with no header is not an EasyWorship bible`() {
        assertFailsWith<IllegalArgumentException> { EasyWorshipBible.parse(ewb(books = emptyMap(), header = false)) }
    }

    @Test
    fun `a verse whose place runs past the text is cut at its end, and an empty one dropped`() {
        val index = java.nio.ByteBuffer.allocate(16).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        index.putInt((0 shl 10) or 900).putInt((1 shl 10) or (1 shl 2))
        index.putInt((50 shl 10) or 3).putInt((1 shl 10) or (2 shl 2))
        val chapters = EasyWorshipBible.chaptersOf(index.array(), "-SShort verse.")
        assertEquals(listOf("Short verse."), chapters.single().verses.map { it.text })
    }
}
