package org.churchpresenter.bibletab

import org.churchpresenter.core.models.bible.SelectedVerse
import org.churchpresenter.core.models.bible.unbracket

/**
 * Telling the operator which half of a split verse is the one on screen. The split itself, and the
 * setting behind it, are in `VerseSplit.kt`.
 */

/**
 * Where the breaks fall in a split verse's line in the browser, and which page is on screen.
 *
 * The operator otherwise has no way to tell the pages apart: the verse list highlights the same
 * row for all of them, so "which part is projected right now" is answerable only by reading the
 * output.
 *
 * [breakOffsets] are indices into the `"N. text"` line as the list draws it, not into the verse
 * text, so the number prefix is already accounted for. [livePage] counts from 0.
 */
internal data class VerseSplitMark(
    val verseNumber: Int,
    val breakOffsets: List<Int>,
    val livePage: Int,
)

/** The chapter line [live] came from, when it is a single verse of the chapter being browsed. */
private fun BibleViewModel.liveVerseLine(live: SelectedVerse): String? {
    if (live.chapter != _selectedChapter.value || live.verseRange.isNotEmpty()) return null
    val bookId = _primaryBible.value?.getBookId(_selectedBookIndex.value) ?: return null
    if (_primaryBible.value?.getBookName(bookId) != live.bookName) return null
    return _verses.value.firstOrNull { verseNumberOf(it) == live.verseNumber }
}

/**
 * How the verse list should mark [live], or null when what is on screen is not part of a split verse.
 *
 * Which page is read off the projected text itself rather than from the page state, so it cannot
 * disagree with the output -- including while Bible Hold has the projector on one page and the
 * operator has already browsed elsewhere.
 */
internal fun BibleViewModel.liveVerseSplitMark(live: SelectedVerse?): VerseSplitMark? {
    val line = live?.takeIf { splitLongVersesEnabled }?.let { liveVerseLine(it) } ?: return null
    val text = verseTextOf(line)
    val pages = versePageCount(text, longVerseWordCount)
    if (pages <= 1) return null
    // Compared without brackets: the output takes them out when the translation asks it to.
    val shown = unbracket(live.verseText).first
    val livePage = splitIntoPages(text, pages).indexOfFirst { unbracket(it).first == shown }
        .takeIf { it >= 0 } ?: return null
    val prefix = line.length - text.length
    return VerseSplitMark(
        verseNumber = live.verseNumber,
        breakOffsets = versePageBreaks(text, pages).map { prefix + it },
        livePage = livePage,
    )
}
