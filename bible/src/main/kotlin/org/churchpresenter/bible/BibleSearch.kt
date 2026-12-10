package org.churchpresenter.bible

/**
 * One verse a text search found.
 *
 * [book], [chapter], [verse] and [verseText] are what the result list shows: the book's display
 * name, the numbers as text, and "Book chapter:verse text". [bookId], [chapterNumber] and
 * [verseNumber] are the same verse in its module's own numbering, so a caller can find it in another
 * translation through [Bible.getCodeReference]; 0 where unknown. [matchedText] is the text the
 * search matched, without the reference in front.
 *
 * A caller that searched one translation and lists the verse as another translation has it fills
 * [matchedIn] with the searched translation's abbreviation and [matchedReference] with the verse's
 * reference there; both are blank when the row is the searched translation's own.
 */
data class BibleSearch(
    val book: String = "",
    val chapter: String = "",
    val verse: String = "",
    val verseText: String = "",
    val bookId: Int = 0,
    val chapterNumber: Int = 0,
    val verseNumber: Int = 0,
    val matchedText: String = "",
    val matchedIn: String = "",
    val matchedReference: String = "",
)
