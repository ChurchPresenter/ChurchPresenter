package org.churchpresenter.bibletab

import kotlin.math.abs

/**
 * Breaking a verse's text into pages. Whether and when that happens, and which page is showing,
 * are in `VerseSplit.kt`.
 */

private val WHITESPACE = Regex("\\s+")

/**
 * How many pages [text] is shown as: one while it is within [wordThreshold] words, otherwise enough
 * that no page holds more than that many.
 *
 * [wordThreshold] is the operator's setting, clamped -- a hand-edited settings file holding 0 would
 * otherwise split every verse in the Bible, including "Jesus wept".
 */
internal fun versePageCount(text: String, wordThreshold: Int): Int {
    val words = text.split(WHITESPACE).count { it.isNotBlank() }
    val perPage = wordThreshold.coerceIn(LONG_VERSE_WORDS_MIN, LONG_VERSE_WORDS_MAX)
    return if (words <= perPage) 1 else (words + perPage - 1) / perPage
}

/** Whether [text] is long enough to be worth showing as more than one page. */
internal fun isLongVerse(text: String, wordThreshold: Int): Boolean = versePageCount(text, wordThreshold) > 1

/**
 * Where [text], trimmed, is broken to show it as [pages] pages: the word boundary closest to each
 * equal share of its length, in order, never inside brackets. Fewer than `pages - 1` when it runs out of boundaries.
 */
internal fun versePageBreaks(text: String, pages: Int): List<Int> {
    val trimmed = text.trim()
    val spaces = breakableSpaces(trimmed)
    val breaks = mutableListOf<Int>()
    for (share in 1 until pages) {
        val target = trimmed.length * share / pages
        val after = breaks.lastOrNull() ?: 0
        breaks += spaces.filter { it > after }.minByOrNull { abs(it - target) } ?: break
    }
    return breaks
}

/**
 * The whitespace in [text] a page may break at: not inside a `[`...`]` run, so a bracketed phrase
 * stays on one page and its brackets can still be resolved there.
 */
private fun breakableSpaces(text: String): List<Int> {
    var depth = 0
    return text.indices.filter { index ->
        when (text[index]) {
            '[' -> depth++
            ']' -> depth = (depth - 1).coerceAtLeast(0)
        }
        depth == 0 && text[index].isWhitespace()
    }
}

/**
 * [text] broken into [pages] pages at [versePageBreaks].
 *
 * Always splits, however short the text: the decision of *whether* to split belongs to the primary
 * translation ([versePageCount] on the first entry), so that a shorter parallel translation of the
 * same verse pages along with it rather than repeating itself. A text with too few words for every
 * page leaves the last ones empty.
 */
internal fun splitIntoPages(text: String, pages: Int): List<String> {
    val trimmed = text.trim()
    val bounds = listOf(0) + versePageBreaks(trimmed, pages) + trimmed.length
    val parts = bounds.zipWithNext { start, end -> trimmed.substring(start, end).trim() }
    return parts + List((pages - parts.size).coerceAtLeast(0)) { "" }
}
