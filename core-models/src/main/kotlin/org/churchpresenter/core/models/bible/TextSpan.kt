package org.churchpresenter.core.models.bible

import kotlinx.serialization.Serializable

/** Characters [start] (inclusive) to [end] (exclusive) of a verse's text. */
@Serializable
data class TextSpan(val start: Int, val end: Int)

/**
 * Where [text]'s `[`...`]` pairs are: each opening bracket's index and its closing one's, in order.
 *
 * A bracket without its partner, or one opened inside another, is not a pair: it is text, not
 * markup, and dropping it would change the verse.
 */
fun bracketPairs(text: String): List<Pair<Int, Int>> {
    if ('[' !in text) return emptyList()
    val pairs = mutableListOf<Pair<Int, Int>>()
    var index = 0
    while (index < text.length) {
        val close = if (text[index] == '[') text.indexOf(']', index + 1) else -1
        val nested = if (close > 0) text.indexOf('[', index + 1) else -1
        if (close > 0 && (nested < 0 || nested > close)) {
            pairs += index to close
            index = close + 1
        } else {
            index++
        }
    }
    return pairs
}

/** [text] with each of its [bracketPairs] taken out, and where the words they held now sit. */
fun unbracket(text: String): Pair<String, List<TextSpan>> {
    val pairs = bracketPairs(text)
    if (pairs.isEmpty()) return text to emptyList()
    val plain = StringBuilder()
    val spans = mutableListOf<TextSpan>()
    var from = 0
    pairs.forEach { (open, close) ->
        plain.append(text, from, open)
        val start = plain.length
        plain.append(text, open + 1, close)
        if (plain.length > start) spans += TextSpan(start, plain.length)
        from = close + 1
    }
    plain.append(text, from, text.length)
    return plain.toString() to spans
}

/**
 * This verse with its brackets taken out and the words they held in [italicSpans]. Unchanged when
 * there is no bracket, so resolving twice keeps the first result.
 */
fun SelectedVerse.unbracketed(): SelectedVerse {
    if ('[' !in verseText) return this
    val (plain, spans) = unbracket(verseText)
    return copy(verseText = plain, italicSpans = spans)
}
