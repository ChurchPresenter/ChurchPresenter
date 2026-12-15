package org.churchpresenter.bible

/*
 * How two translations are lined up, as SoftProjector (whose format `.spb` is) does it.
 *
 * Every row carries a code, `BxxxCyyyVzzz`, and a code is a label: two translations hold the same
 * words where they carry the same code, whatever numbers they print. A printed verse is all the rows
 * printed under its number, so it is all their codes; the other translation shows every row whose
 * code is among them, once each, in its own reading order, under its own reference.
 *
 * SoftProjector's matched Bibles (its KJV, Synodal and Ohienko) lean on that three ways: a verse one
 * translation joins is two rows under one number (Ohienko Acts 19:40 holds 19:40 and 19:41); a verse
 * cut at a different word is split into pieces whose code has a fourth verse digit (KJV 2 Cor 10:5 is
 * `V005` "Casting down imaginations," and `V0050` the rest); and one code can be printed under two
 * numbers (Ohienko Rev 12:18 and 13:1 are both 13:1's code).
 */

/** A piece code's fourth verse digit: `B047C010V0050`. */
private val PIECE_CODE = Regex("(B\\d{3}C\\d{3}V\\d{3})\\d")

/**
 * One translation's text for a set of codes, with the reference it prints for them.
 *
 * @property book the book's number, which every module shares.
 * @property bookName the book's name in this translation.
 * @property verseText the text of every row found, once each, joined in reading order.
 * @property displayChapter the chapter this translation prints for the first row found.
 * @property displayVerse the verse number this translation prints for the first row found.
 * @property verseRange the verses after `chapter:` when the passage covers more than one printed
 *   verse: `40-41`, `3,5`, or `42-21:1` when it runs into the next chapter. Empty for one verse.
 */
data class CodePassage(
    val book: Int,
    val bookName: String,
    val verseText: String,
    val displayChapter: Int,
    val displayVerse: Int,
    val verseRange: String,
)

/**
 * The codes of the verse this Bible prints as [book] [chapter]:[verseNumber], in reading order: one,
 * or one per row where the verse is stored as several. Empty when the verse is not in the module.
 *
 * A code this Bible keeps no pieces of means the whole verse, so its pieces' codes follow it: another
 * Bible that cuts the verse (`V005`, `V0050`) then shows all of it. A code this Bible does keep pieces
 * of means only the part it holds.
 */
fun Bible.getCodeIds(book: Int, chapter: Int, verseNumber: Int): List<String> =
    rowsPrintedAs(book, chapter, verseNumber).flatMap(::codesOf).distinct().flatMap { code ->
        val pieces = if (PIECE_CODE.matches(code)) emptyList() else PIECE_DIGITS.map { "$code$it" }
        if (pieces.any { rowsWithCode(it).isNotEmpty() }) listOf(code) else listOf(code) + pieces
    }

/**
 * This Bible's passage for [codeIds], the codes of a verse or verses in another translation.
 *
 * Each code is matched exactly. A piece code this Bible does not have (`V0050`, where it keeps
 * verse 5 whole) falls back to the whole verse; a code it does not have at all falls back to the
 * verse its numbers name, as [Bible.getVerseDetailsByCode] does. A row reached by two codes is shown
 * once. Null when nothing is found.
 */
fun Bible.getPassageByCodeIds(codeIds: List<String>): CodePassage? {
    val rows = codeIds.flatMap(::rowsForCode).distinctBy(::readingPosition).sortedBy(::readingPosition)
    val first = rows.firstOrNull() ?: return null
    return CodePassage(
        book = first.book,
        bookName = getBookName(first.book) ?: "Book ${first.book}",
        verseText = joinedText(rows),
        displayChapter = first.chapter,
        displayVerse = first.verseNumber,
        verseRange = printedRange(rows.map { it.chapter to it.verseNumber }.distinct()),
    )
}

/**
 * Whether some row of this Bible holds the KJV verse [book] [chapter]:[verse], whole or a piece of it,
 * by its own code or through [NumberingMap]; whatever number it is printed under.
 */
fun Bible.holdsCode(book: Int, chapter: Int, verse: Int): Boolean {
    val code = VersePlace(book, chapter, verse).code
    return rowsWithCode(code).isNotEmpty() || PIECE_DIGITS.any { rowsWithCode("$code$it").isNotEmpty() }
}

/** The rows [codeId] reaches here: its own, else its whole verse's for a piece, else by its numbers. */
private fun Bible.rowsForCode(codeId: String): List<BibleVerse> =
    rowsWithCode(codeId)
        .ifEmpty { PIECE_CODE.matchEntire(codeId)?.let { rowsWithCode(it.groupValues[1]) }.orEmpty() }
        .ifEmpty { rowsByNumbers(codeId) }

/** The fourth verse digits a piece code can end in. */
private val PIECE_DIGITS = '0'..'9'

/** The rows of the verse [codeId]'s numbers name here, as [Bible.getVerseDetailsByCode] finds it. */
private fun Bible.rowsByNumbers(codeId: String): List<BibleVerse> {
    val found = parseVerseCode(codeId)?.let { (book, chapter, verse) -> getVerseDetailsByCode(book, chapter, verse) }
        ?: return emptyList()
    val bookId = getBookIdByName(found.bookName) ?: return emptyList()
    return rowsPrintedAs(bookId, found.displayChapter, found.displayVerse)
}

/** [rows]' text joined into one passage, as [Bible.getChapter] joins a verse stored as several rows. */
internal fun joinedText(rows: List<BibleVerse>): String =
    rows.map { it.verseText.trim() }.filter { it.isNotEmpty() }.joinToString(" ")

/** The part of a reference after `chapter:` for [places] (chapter, verse) in reading order; empty for one. */
internal fun printedRange(places: List<Pair<Int, Int>>): String {
    if (places.size < 2) return ""
    val first = places.first()
    val last = places.last()
    if (places.any { it.first != first.first }) return "${first.second}-${last.first}:${last.second}"
    val numbers = places.map { it.second }.sorted()
    val contiguous = numbers.zipWithNext().all { (a, b) -> b == a + 1 }
    return if (contiguous) "${numbers.first()}-${numbers.last()}" else numbers.joinToString(",")
}
