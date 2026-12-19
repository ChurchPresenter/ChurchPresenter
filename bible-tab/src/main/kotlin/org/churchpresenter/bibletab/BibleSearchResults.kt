package org.churchpresenter.bibletab

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.bible_found_results_bible
import org.churchpresenter.strings.generated.resources.bible_found_results_book
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import org.churchpresenter.strings.generated.resources.bible_search_matched_in
import org.churchpresenter.sharedui.composables.initialPassClickable
import org.churchpresenter.sharedui.utils.highlightedText
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.layout.ColumnScope
import org.churchpresenter.bible.BibleSearch
import org.churchpresenter.sharedui.composables.BibleVerseRowShape
import org.churchpresenter.sharedui.composables.bibleListCard
import org.churchpresenter.sharedui.composables.bibleRowColors
import org.churchpresenter.sharedui.composables.rememberRowHover
import org.churchpresenter.sharedui.composables.rowPad
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16

/**
 * The list a text search produced, with the matched words picked out of each verse, under a count
 * that says where it searched.
 */
@Composable
internal fun ColumnScope.BibleSearchResults(
    results: List<BibleSearch>,
    query: String,
    /** The book the search was limited to, or null for the entire Bible. */
    scopeBook: String?,
    onResultChosen: (BibleSearch) -> Unit,
    /** The result the arrow keys reached from the search box; -1 for none. */
    highlightedIndex: Int = -1,
    /** Whether bracketed words are shown in italics with the brackets taken out, as the outputs do. */
    italicBrackets: Boolean = false,
    /**
     * For a search in another translation: true lists only the verse it matched there, false the
     * primary's verse with the matched line under it.
     */
    showMatchOnly: Boolean = false,
) {
        Column(
            modifier = Modifier.fillMaxWidth().weight(1f)
                .padding(start = spacing04, end = spacing04, bottom = spacing04)
                .bibleListCard()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().height(40.dp)
                    .padding(horizontal = spacing16),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (scopeBook == null) {
                        stringResource(Res.string.bible_found_results_bible, results.size)
                    } else {
                        stringResource(Res.string.bible_found_results_book, results.size, scopeBook)
                    },
                    style = AppTheme.typography.captionSmall,
                    color = AppTheme.colors.onSurfaceVariant.copy(alpha = 0.7f),
                )
            }
            Box(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                val listState = rememberLazyListState()
                LaunchedEffect(highlightedIndex) {
                    if (highlightedIndex >= 0 && !listState.layoutInfo.showsWhole(highlightedIndex)) {
                        listState.animateScrollToItem(highlightedIndex)
                    }
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = spacing08, end = spacing12, bottom = spacing10),
                    verticalArrangement = Arrangement.spacedBy(rowPad(spacing02)),
                ) {
                    itemsIndexed(results) { index, result ->

                        val (hover, hovered) = rememberRowHover()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(BibleVerseRowShape)
                                .background(
                                    bibleRowColors(selected = index == highlightedIndex, hovered = hovered).background
                                )
                                .hoverable(hover)
                                .initialPassClickable { onResultChosen(result) }
                                .padding(
                                    start = rowPad(spacing12), top = rowPad(spacing08),
                                    end = rowPad(spacing10), bottom = rowPad(spacing08),
                                ),
                        ) {
                            SearchResultText(result, query, italicBrackets, showMatchOnly)
                        }
                    }
                }
                VerticalScrollbar(
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                    adapter = rememberScrollbarAdapter(scrollState = listState)
                )
            }
        }
}

/**
 * One result's text. A verse the primary was searched for is its own line, as it always was. A
 * verse found in another translation is the primary's verse with the matched line under it, or the
 * matched line alone when [showMatchOnly] is on or the primary does not have that verse.
 */
@Composable
private fun SearchResultText(result: BibleSearch, query: String, italicBrackets: Boolean, showMatchOnly: Boolean) {
    val bodyStyle = AppTheme.typography.body.copy(lineHeight = AppTheme.typography.body.fontSize * 1.55f)
    val primaryLine = markedText(result.verseText, query, italicBrackets)
    if (result.matchedIn.isEmpty()) {
        Text(text = primaryLine, style = bodyStyle, color = AppTheme.colors.onSurface)
        return
    }
    val matchedPrefix = stringResource(Res.string.bible_search_matched_in, result.matchedIn, result.matchedReference)
    val matchedText = markedText(result.matchedText, query, italicBrackets)
    val matchedLine = buildAnnotatedString {
        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(matchedPrefix) }
        append(" ")
        append(matchedText)
    }
    if (showMatchOnly || result.bookId == 0) {
        Text(text = matchedLine, style = bodyStyle, color = AppTheme.colors.onSurface)
        return
    }
    Text(text = primaryLine, style = bodyStyle, color = AppTheme.colors.onSurface)
    Text(
        text = matchedLine,
        modifier = Modifier.padding(top = spacing02),
        style = AppTheme.typography.captionSmall,
        color = AppTheme.colors.onSurfaceVariant,
    )
}

/** [text] with [query] picked out, in italics where it is bracketed when [italicBrackets] is on. */
@Composable
private fun markedText(text: String, query: String, italicBrackets: Boolean): AnnotatedString =
    if (italicBrackets) italicHighlightedText(text, query) else highlightedText(text, query)
