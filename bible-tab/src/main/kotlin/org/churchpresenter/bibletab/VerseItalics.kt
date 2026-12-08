package org.churchpresenter.bibletab

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import org.churchpresenter.core.models.bible.bracketPairs
import org.churchpresenter.core.models.bible.unbracket
import org.churchpresenter.sharedui.utils.highlightedText

/** Whether the verse list draws bracketed words in italics, as the outputs do; see `BracketMarkupFeature`. */
internal val LocalItalicBrackets = compositionLocalOf { false }

/**
 * [this] with each bracket pair taken out and the words it held in italics -- styles already on the
 * line, such as the dimmed pages, stay on the characters they were on.
 */
internal fun AnnotatedString.withItalicBrackets(): AnnotatedString {
    val pairs = bracketPairs(text)
    if (pairs.isEmpty()) return this
    val source = this
    return buildAnnotatedString {
        var from = 0
        pairs.forEach { (open, close) ->
            append(source.subSequence(from, open))
            val start = length
            append(source.subSequence(open + 1, close))
            addStyle(SpanStyle(fontStyle = FontStyle.Italic), start, length)
            from = close + 1
        }
        append(source.subSequence(from, source.length))
    }
}

/**
 * A search result's text with its brackets taken out, [query] highlighted in what is left, and the
 * bracketed words in italics -- so a phrase found across a bracket is highlighted whole.
 */
@Composable
internal fun italicHighlightedText(raw: String, query: String): AnnotatedString {
    val (plain, spans) = unbracket(raw)
    val highlighted = highlightedText(plain, query)
    if (spans.isEmpty()) return highlighted
    return buildAnnotatedString {
        append(highlighted)
        spans.forEach { addStyle(SpanStyle(fontStyle = FontStyle.Italic), it.start, it.end) }
    }
}
