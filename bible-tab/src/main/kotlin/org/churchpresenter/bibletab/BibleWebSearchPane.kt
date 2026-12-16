package org.churchpresenter.bibletab

import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.icons.generated.resources.ic_arrow_down
import org.churchpresenter.icons.generated.resources.ic_arrow_up
import org.jetbrains.compose.resources.painterResource
import org.churchpresenter.theme.AppTheme
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import org.churchpresenter.hosanna.composables.progress.ProgressSpinner
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.churchpresenter.sharedui.composables.PaneTab
import org.churchpresenter.sharedui.composables.PaneTabRow
import org.churchpresenter.sharedui.composables.SearchFieldFocus
import org.churchpresenter.sharedui.composables.bibleListCard
import org.churchpresenter.sharedui.composables.rememberSearchFieldValue
import org.churchpresenter.sharedui.composables.selectAllOnFirstClick
import org.churchpresenter.sharedui.utils.UrlOpener
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.bible_web_about_gateway
import org.churchpresenter.strings.generated.resources.bible_web_about_google
import org.churchpresenter.strings.generated.resources.bible_web_found_in
import org.churchpresenter.strings.generated.resources.bible_web_hint_gateway
import org.churchpresenter.strings.generated.resources.bible_web_hint_google
import org.churchpresenter.strings.generated.resources.bible_web_hint_topic
import org.churchpresenter.strings.generated.resources.bible_web_hint_words
import org.churchpresenter.strings.generated.resources.bible_web_none
import org.churchpresenter.strings.generated.resources.bible_web_search
import org.churchpresenter.strings.generated.resources.bible_web_not_in_bible
import org.churchpresenter.strings.generated.resources.bible_web_offline
import org.churchpresenter.strings.generated.resources.bible_web_open_external
import org.churchpresenter.strings.generated.resources.bible_web_search_button
import org.churchpresenter.strings.generated.resources.bible_web_source_topic
import org.churchpresenter.strings.generated.resources.bible_web_source_words
import org.churchpresenter.strings.generated.resources.bible_web_tab_gateway
import org.churchpresenter.strings.generated.resources.bible_web_tab_google
import org.churchpresenter.strings.generated.resources.bible_web_tab_verses
import org.churchpresenter.strings.generated.resources.bible_web_topic
import org.churchpresenter.strings.generated.resources.bible_web_words
import org.churchpresenter.theme.components.RaisedButton
import org.jetbrains.compose.resources.stringResource

/** The searcher the panel asks; a test provides one that answers without the network. */
val LocalWebVerseSearcher = compositionLocalOf { WebVerseSearcher() }

/** Test handles for the web search panel. */
internal const val WEB_SEARCH_FIELD_TAG = "bible_web_search_field"

/** Opens a web page in the operator's browser; a test provides its own to see what was opened. */
internal val LocalWebPageOpener = staticCompositionLocalOf<(String) -> Unit> { { url -> UrlOpener.launch(url) } }

/**
 * Draws a web page inside the panel -- the app provides its built-in browser here, while that
 * browser is ready. Unprovided (null), a Google or Bible Gateway search opens the operator's own
 * browser instead.
 */
val LocalWebPageView = compositionLocalOf<(@Composable (url: String, modifier: Modifier) -> Unit)?> { null }
internal const val WEB_RESULT_TAG = "bible_web_result_"

/** How a result reads here: its reference in the loaded Bible's names, and that Bible's wording if it has the verse. */
internal data class WebVerseLabel(val reference: String, val localText: String?)

/** What the panel holds between searches -- the query, the kind, what came back -- for as long as the tab is open. */
@Stable
internal class WebSearchState {
    var source by mutableStateOf(WebSearchSource.VERSES)

    // Words first: a half-remembered wording is what an operator most often has to hand.
    var kind by mutableStateOf(WebSearchKind.QUOTE)
    var query by mutableStateOf("")
    var results by mutableStateOf<List<WebVerse>>(emptyList())
    var searchedFor by mutableStateOf<String?>(null)
    var searching by mutableStateOf(false)
    var offline by mutableStateOf(false)

    /** The result last clicked that the loaded Bible does not have, to say so on its row. */
    var missing by mutableStateOf<WebVerse?>(null)

    /** The page each browser source last searched, shown in the panel by the built-in browser. */
    var pages by mutableStateOf<Map<WebSearchSource, String>>(emptyMap())
    var job: Job? = null

    /** Moves the keyboard into the search box with its words selected, so typing starts afresh. */
    val focus = SearchFieldFocus()
}

/**
 * The Web search tab under the Bible browser: verses about a topic, or the verse a half-remembered
 * wording comes from, found on the web. A click selects the verse in the loaded Bible -- it does not
 * go live -- so it can be read before it is shown.
 */
@Composable
internal fun BibleWebSearchPane(
    state: WebSearchState,
    bibleName: String,
    label: (WebVerse) -> WebVerseLabel,
    /** Selects [WebVerse] in the loaded Bible; false when that Bible does not have it. */
    onOpen: (WebVerse) -> Boolean,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val searcher = LocalWebVerseSearcher.current
    val scope = rememberCoroutineScope()
    val openPage = LocalWebPageOpener.current
    val pageView = LocalWebPageView.current
    fun search() {
        val query = state.query.trim()
        if (query.isEmpty()) return
        state.source.browserUrl(query)?.let { url ->
            if (pageView != null) state.pages += state.source to url else openPage(url)
            return
        }
        state.job?.cancel()
        state.searching = true
        state.offline = false
        state.missing = null
        val kind = state.kind
        state.job = scope.launch {
            try {
                state.results = searcher.search(kind, query)
                state.searchedFor = query
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                state.results = emptyList()
                state.searchedFor = null
                state.offline = true
            } finally {
                state.searching = false
            }
        }
    }
    Column(modifier.bibleListCard()) {
        WebSearchHeading(state, expanded, onToggleExpanded)
        if (expanded) Column(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            WebSearchBar(state, ::search)
            val page = state.pages[state.source]
            when {
                state.source == WebSearchSource.VERSES ->
                    WebResults(state, bibleName, label, onOpen, Modifier.weight(1f))
                page != null && pageView != null -> WebPage(page, pageView, openPage, Modifier.weight(1f))
                else -> Spacer(Modifier.weight(1f))
            }
            if (state.source == WebSearchSource.VERSES || page == null || pageView == null) {
                Text(
                    text = stringResource(
                        when {
                            state.source == WebSearchSource.GOOGLE -> Res.string.bible_web_about_google
                            state.source == WebSearchSource.BIBLE_GATEWAY -> Res.string.bible_web_about_gateway
                            state.kind == WebSearchKind.TOPIC -> Res.string.bible_web_source_topic
                            else -> Res.string.bible_web_source_words
                        },
                    ),
                    style = AppTheme.typography.captionSmall,
                    color = AppTheme.colors.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * The panel's heading, which it is dragged by like the Book and Chapter columns, with the places to
 * search beside it. Choosing one puts the keyboard back in the search box with its words selected.
 */
@Composable
private fun WebSearchHeading(state: WebSearchState, expanded: Boolean, onToggleExpanded: () -> Unit) {
    fun choose(source: WebSearchSource) {
        state.source = source
        state.focus.focusAndSelectAll()
    }
    Row(
        modifier = Modifier.fillMaxWidth().height(BIBLE_HEADER_HEIGHT).padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BibleListHeaderLabel(stringResource(Res.string.bible_web_search))
        PaneTabRow {
            PaneTab(stringResource(Res.string.bible_web_tab_verses), state.source == WebSearchSource.VERSES) {
                choose(WebSearchSource.VERSES)
            }
            PaneTab(stringResource(Res.string.bible_web_tab_google), state.source == WebSearchSource.GOOGLE) {
                choose(WebSearchSource.GOOGLE)
            }
            PaneTab(stringResource(Res.string.bible_web_tab_gateway), state.source == WebSearchSource.BIBLE_GATEWAY) {
                choose(WebSearchSource.BIBLE_GATEWAY)
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        IconButton(
            icon = painterResource(if (expanded) IconRes.drawable.ic_arrow_down else IconRes.drawable.ic_arrow_up),
            contentDescription = stringResource(Res.string.bible_web_search),
            onClick = onToggleExpanded,
            size = IconButtonSize.Compact,
            hierarchy = ButtonHierarchy.Tertiary,
        )
    }
}

/** A Google or Bible Gateway page in the built-in browser, with a way out to the operator's own. */
@Composable
private fun WebPage(
    url: String,
    pageView: @Composable (url: String, modifier: Modifier) -> Unit,
    openPage: (String) -> Unit,
    modifier: Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Text(
                text = stringResource(Res.string.bible_web_open_external),
                style = AppTheme.typography.captionSmall,
                color = AppTheme.colors.primary,
                modifier = Modifier.clickable { openPage(url) }.padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth().clip(AppTheme.shapes.s)) { pageView(url, Modifier.fillMaxSize()) }
    }
}

@Composable
private fun WebSearchBar(state: WebSearchState, onSearch: () -> Unit) {
    val hint = stringResource(
        when {
            state.source == WebSearchSource.GOOGLE -> Res.string.bible_web_hint_google
            state.source == WebSearchSource.BIBLE_GATEWAY -> Res.string.bible_web_hint_gateway
            state.kind == WebSearchKind.TOPIC -> Res.string.bible_web_hint_topic
            else -> Res.string.bible_web_hint_words
        },
    )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        // Topic and Words are how the in-panel search reads the query; a browser search needs neither.
        if (state.source == WebSearchSource.VERSES) {
            PaneTabRow {
                PaneTab(stringResource(Res.string.bible_web_topic), state.kind == WebSearchKind.TOPIC) {
                    state.kind = WebSearchKind.TOPIC
                    state.focus.focusAndSelectAll()
                }
                PaneTab(stringResource(Res.string.bible_web_words), state.kind == WebSearchKind.QUOTE) {
                    state.kind = WebSearchKind.QUOTE
                    state.focus.focusAndSelectAll()
                }
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(34.dp)
                .background(AppTheme.colors.surfaceContainerHigh, AppTheme.shapes.m)
                .border(1.dp, AppTheme.colors.outlineVariant, AppTheme.shapes.m)
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (state.query.isEmpty()) {
                Text(
                    hint,
                    style = AppTheme.typography.caption,
                    color = AppTheme.colors.onSurfaceVariant.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            var value by rememberSearchFieldValue(state.query, state.focus)
            BasicTextField(
                value = value,
                onValueChange = {
                    value = it
                    state.query = it.text
                },
                singleLine = true,
                textStyle = AppTheme.typography.body.copy(color = AppTheme.colors.onSurface),
                cursorBrush = SolidColor(AppTheme.colors.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(WEB_SEARCH_FIELD_TAG)
                    // Coming back to the box selects what was searched last, for a quick Backspace.
                    .selectAllOnFirstClick(state.focus)
                    .focusRequester(state.focus.requester)
                    .semantics { contentDescription = hint }
                    // Enter searches here; it must not reach the tab, where it means Go Live.
                    .onPreviewKeyEvent { event ->
                        val enter = event.key == Key.Enter || event.key == Key.NumPadEnter
                        if (enter && event.type == KeyEventType.KeyDown) onSearch()
                        enter
                    },
            )
        }
        RaisedButton(onClick = onSearch, enabled = state.query.isNotBlank() && !state.searching) {
            Text(stringResource(Res.string.bible_web_search_button))
        }
    }
}

@Composable
private fun WebResults(
    state: WebSearchState,
    bibleName: String,
    label: (WebVerse) -> WebVerseLabel,
    onOpen: (WebVerse) -> Boolean,
    modifier: Modifier,
) {
    Box(modifier.fillMaxWidth()) {
        val searchedFor = state.searchedFor
        val message = when {
            state.searching -> null
            state.offline -> stringResource(Res.string.bible_web_offline)
            searchedFor != null && state.results.isEmpty() -> stringResource(Res.string.bible_web_none, searchedFor)
            else -> null
        }
        when {
            state.searching -> ProgressSpinner(Modifier.align(Alignment.Center))
            message != null -> Text(
                message,
                style = AppTheme.typography.caption,
                color = AppTheme.colors.onSurfaceVariant,
                modifier = Modifier.align(Alignment.Center).padding(8.dp),
            )
            else -> {
                val listState = rememberLazyListState()
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize().padding(end = 10.dp)) {
                    itemsIndexed(state.results, key = { _, v -> "${v.book}:${v.chapter}:${v.verse}" }) { index, verse ->
                        WebResultRow(
                            index = index,
                            verse = verse,
                            label = remember(verse, bibleName) { label(verse) },
                            missingFrom = bibleName.takeIf { state.missing == verse },
                            onClick = { state.missing = if (onOpen(verse)) null else verse },
                        )
                    }
                }
                VerticalScrollbar(
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                    adapter = rememberScrollbarAdapter(listState),
                )
            }
        }
    }
}

@Composable
private fun WebResultRow(index: Int, verse: WebVerse, label: WebVerseLabel, missingFrom: String?, onClick: () -> Unit) {
    val note = when {
        missingFrom != null -> stringResource(Res.string.bible_web_not_in_bible, missingFrom)
        verse.foundIn.isNotEmpty() -> stringResource(Res.string.bible_web_found_in, verse.foundIn.joinToString(", "))
        else -> listOf(verse.translation, verse.note).filter { it.isNotBlank() }.joinToString(" · ")
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (index % 2 == 0) AppTheme.colors.surface
                else AppTheme.colors.surfaceVariant.copy(alpha = 0.5f),
                AppTheme.shapes.s,
            )
            .clickable(onClickLabel = label.reference, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag(WEB_RESULT_TAG + index),
    ) {
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = AppTheme.colors.primary)) {
                    append(label.reference)
                }
                append("  ")
                // The loaded Bible's own words where it has the verse; the source's, in italics, where not.
                if (label.localText != null) append(label.localText)
                else withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(verse.text) }
            },
            style = AppTheme.typography.caption,
            color = AppTheme.colors.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (note.isNotBlank()) {
            Text(
                note,
                style = AppTheme.typography.captionSmall,
                color = if (missingFrom != null) {
                    AppTheme.colors.error
                } else {
                    AppTheme.colors.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
