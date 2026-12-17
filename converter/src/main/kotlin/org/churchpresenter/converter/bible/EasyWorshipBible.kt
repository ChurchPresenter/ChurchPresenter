package org.churchpresenter.converter.bible

import org.churchpresenter.bibleformats.BibleBook
import org.churchpresenter.bibleformats.BibleChapter
import org.churchpresenter.bibleformats.BibleVerse
import org.churchpresenter.bibleformats.ParsedBible
import org.churchpresenter.bibleformats.XmlToSpbConverter
import org.churchpresenter.converter.library.RtfText
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.sql.Connection
import java.sql.DriverManager
import java.util.zip.Inflater

/**
 * Reads an EasyWorship Bible (`.ewb`, EasyWorship 6 and 7) into the same [ParsedBible] the XML
 * readers produce, so it is written out as `.spb` by the one writer.
 *
 * An `.ewb` is a SQLite database:
 *  - `header` -- the translation's name, abbreviation, language and licence (RTF). A non-zero
 *    `key` means the text is encrypted, which this does not read.
 *  - `books` -- one row per book, its `rowid` the book's number in the 66-book canon (a New
 *    Testament with Psalms and Proverbs holds rows 19, 20, 22 and 40 to 66).
 *  - `streams` -- the book's whole text, zlib-compressed, under the same `rowid`: the verses one
 *    after another after a two-character `-S` lead-in.
 *  - `books.verse_info` -- eight bytes per verse, little-endian: where its text is, then which
 *    verse it is. The first word holds the verse's length in its low 10 bits and its start, counted
 *    in characters from after the lead-in, in the bits above, up to bit 28 (the top three are
 *    flags). The second holds the chapter in bits 10-17 and the verse in bits 2-9; the book bits
 *    above them overflow past book 63, so the book is taken from the row instead.
 */
object EasyWorshipBible {

    const val EXTENSION = "ewb"

    private const val STREAM_LEAD_IN = 2
    private const val RECORD_BYTES = 8
    private const val LENGTH_BITS = 10
    private const val LENGTH_MASK = (1 shl LENGTH_BITS) - 1
    private const val POSITION_MASK = 0x1FFF_FFFF
    private const val VERSE_SHIFT = 2
    private const val CHAPTER_SHIFT = 10
    private const val BYTE_MASK = 0xFF

    fun isEwb(file: File): Boolean = file.extension.equals(EXTENSION, ignoreCase = true)

    /** The Bible in [file], or an [IllegalArgumentException] saying why it cannot be read. */
    fun parse(file: File): ParsedBible = DriverManager.getConnection("jdbc:sqlite:${file.absolutePath}").use { db ->
        val header = readHeader(db)
        require(header.key == 0L) { "${file.name} is an encrypted EasyWorship Bible, which cannot be converted" }
        val books = readBooks(db)
        require(books.isNotEmpty()) { "No books in ${file.name}" }
        ParsedBible(
            name = header.name.ifBlank { file.nameWithoutExtension },
            description = header.name,
            language = header.language.lowercase().ifBlank { null },
            books = books,
            title = header.name,
            identifier = header.abbreviation,
            rights = header.rights,
            source = "EasyWorship",
        )
    }

    /** Reads [input] -- an `.ewb` or a Zefania XML Bible -- and writes it to [outputFile] as `.spb`. */
    fun convertAny(input: File, outputFile: File) = XmlToSpbConverter.write(parseAny(input), outputFile)

    /** An `.ewb` through [parse]; anything else as a Zefania XML Bible. */
    fun parseAny(input: File): ParsedBible = if (isEwb(input)) parse(input) else XmlToSpbConverter.parse(input)

    private class Header(
        val key: Long,
        val name: String,
        val abbreviation: String,
        val language: String,
        val rights: String,
    )

    private const val HEADER_QUERY =
        "SELECT key, name, abbrev_name, lang_code, copyright, license FROM header LIMIT 1"
    private const val BOOKS_QUERY =
        "SELECT b.rowid, b.name, b.verse_info, s.stream FROM books b " +
            "JOIN streams s ON s.rowid = b.rowid ORDER BY b.rowid"

    private fun readHeader(db: Connection): Header = db.createStatement().use { st ->
        st.executeQuery(HEADER_QUERY).use { rs ->
            require(rs.next()) { "Not an EasyWorship Bible: it has no header" }
            Header(
                key = rs.getLong("key"),
                name = rs.getString("name").orEmpty().trim(),
                abbreviation = rs.getString("abbrev_name").orEmpty().trim(),
                language = rs.getString("lang_code").orEmpty().trim(),
                rights = rightsOf(rs.getString("copyright").orEmpty(), rs.getString("license").orEmpty()),
            )
        }
    }

    /** The copyright line where there is one, else the licence -- RTF in EasyWorship 7 -- as one line. */
    private fun rightsOf(copyright: String, licence: String): String {
        if (copyright.isNotBlank()) return copyright.trim()
        val plain = if (licence.startsWith("{\\rtf")) RtfText.toPlainText(licence) else licence
        return plain.lines().map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" ")
    }

    private fun readBooks(db: Connection): List<BibleBook> = db.createStatement().use { st ->
        st.executeQuery(BOOKS_QUERY).use { rs ->
            buildList {
                while (rs.next()) {
                    val text = inflate(rs.getBytes("stream"))
                    val chapters = chaptersOf(rs.getBytes("verse_info") ?: ByteArray(0), text)
                    if (chapters.isNotEmpty()) add(BibleBook(rs.getInt("rowid"), rs.getString("name").trim(), chapters))
                }
            }
        }
    }

    /** The book's verses, read from its [index] out of its [text], grouped into chapters in order. */
    internal fun chaptersOf(index: ByteArray, text: String): List<BibleChapter> {
        val codePoints = text.codePoints().toArray()
        val buffer = ByteBuffer.wrap(index).order(ByteOrder.LITTLE_ENDIAN)
        val byChapter = linkedMapOf<Int, MutableList<BibleVerse>>()
        while (buffer.remaining() >= RECORD_BYTES) {
            val place = buffer.int
            val ref = buffer.int
            val start = STREAM_LEAD_IN + ((place and POSITION_MASK) ushr LENGTH_BITS)
            val end = minOf(start + (place and LENGTH_MASK), codePoints.size)
            val verseText = if (start < end) String(codePoints, start, end - start).trim() else ""
            if (verseText.isEmpty()) continue
            val chapter = (ref ushr CHAPTER_SHIFT) and BYTE_MASK
            val verse = (ref ushr VERSE_SHIFT) and BYTE_MASK
            byChapter.getOrPut(chapter) { mutableListOf() }.add(BibleVerse(verse, verseText))
        }
        return byChapter.map { (number, verses) -> BibleChapter(number, verses) }
    }

    private fun inflate(compressed: ByteArray): String {
        val inflater = Inflater()
        return try {
            inflater.setInput(compressed)
            val out = java.io.ByteArrayOutputStream(compressed.size * 3)
            val chunk = ByteArray(64 * 1024)
            while (!inflater.finished()) {
                val n = inflater.inflate(chunk)
                if (n == 0 && (inflater.needsInput() || inflater.needsDictionary())) break
                out.write(chunk, 0, n)
            }
            out.toString(Charsets.UTF_8)
        } finally {
            inflater.end()
        }
    }
}
