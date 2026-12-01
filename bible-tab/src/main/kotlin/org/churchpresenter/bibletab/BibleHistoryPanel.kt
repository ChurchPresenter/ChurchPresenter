package org.churchpresenter.bibletab

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.TooltipPlacement
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.material3.Icon
import org.churchpresenter.theme.components.KeyIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import org.churchpresenter.sharedui.composables.DragHandle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.gestures.Orientation
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.bible_history
import org.churchpresenter.strings.generated.resources.bible_history_clear
import org.churchpresenter.strings.generated.resources.bible_history_empty
import org.churchpresenter.strings.generated.resources.bible_web_search
import org.churchpresenter.sharedui.composables.PaneTab
import org.churchpresenter.sharedui.composables.PaneTabRow
import org.churchpresenter.icons.generated.resources.ic_arrow_down
import org.churchpresenter.icons.generated.resources.ic_arrow_up
import org.churchpresenter.icons.generated.resources.ic_delete
import org.churchpresenter.sharedui.composables.initialPassCombinedClickable
import org.churchpresenter.theme.semantic
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.sharedui.composables.bibleListCard

private const val SELECTION_BAR_WIDTH = 4f

/** Test handle for the panel's resizing top edge. */
internal const val BIBLE_PANEL_RESIZE_TAG = "bible_panel_resize"

/** The panel's body height when none is given -- room for a few history rows. */
private const val DEFAULT_BODY_HEIGHT_DP = 120

/** How short and how tall the panel's body may be dragged. */
const val BIBLE_PANEL_MIN_HEIGHT_DP = 80
const val BIBLE_PANEL_MAX_HEIGHT_DP = 600

/**
 * The card under the verse list: the verses shown this session and, beside them as a second tab,
 * the web search for verses ([webSearch]). It folds away to its header with the arrow.
 *
 * Without [webSearch] it is the history alone, and has nothing to show until a verse has been.
 */
@Composable
internal fun BibleHistoryPanel(
    entries: List<BibleViewModel.HistoryEntry>,
    expanded: Boolean,
    selectedIndex: Int,
    onToggleExpanded: () -> Unit,
    onClear: () -> Unit,
    onEntryClick: (Int) -> Unit,
    onEntryDoubleClick: (Int) -> Unit,
    webSearch: (@Composable (Modifier) -> Unit)? = null,
    /** Whether the web search tab is the one open, rather than the history. */
    showWeb: Boolean = false,
    onShowWeb: (Boolean) -> Unit = {},
    /** The body's height, in dp; null keeps it fixed, with no handle to drag. */
    heightDp: Int? = null,
    /** The height as the top edge is dragged, then once more when it is let go ([onHeightCommit]). */
    onHeightChange: (Int) -> Unit = {},
    onHeightCommit: () -> Unit = {},
) {
    if (entries.isEmpty() && webSearch == null) return
    val web = webSearch != null && showWeb
    // Its own card under the verse card; the gap lives here so an empty history leaves none.
    val bodyHeight = (heightDp ?: DEFAULT_BODY_HEIGHT_DP).dp
    val density = LocalDensity.current
    Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp).bibleListCard()) {
        // The top edge: dragged up, the panel grows into the verse list above it; down, it shrinks.
        if (heightDp != null && expanded) {
            DragHandle(
                orientation = Orientation.Vertical,
                onDragEnd = onHeightCommit,
                modifier = Modifier.testTag(BIBLE_PANEL_RESIZE_TAG),
            ) { deltaPx ->
                val grown = heightDp - with(density) { deltaPx.toDp() }.value
                onHeightChange(grown.toInt().coerceIn(BIBLE_PANEL_MIN_HEIGHT_DP, BIBLE_PANEL_MAX_HEIGHT_DP))
            }
        }
        PanelHeader(
            expanded = expanded,
            tabs = webSearch != null,
            showWeb = web,
            canClear = !web && entries.isNotEmpty(),
            onToggleExpanded = onToggleExpanded,
            // The open tab's own name folds the panel, as the History heading always did; the
            // other tab's switches to it, unfolding the panel if it was folded.
            onShowWeb = { open ->
                if (open == web) {
                    onToggleExpanded()
                } else {
                    onShowWeb(open)
                    if (!expanded) onToggleExpanded()
                }
            },
            onClear = onClear,
        )
        AnimatedVisibility(visible = expanded) {
            if (web) {
                webSearch(Modifier.fillMaxWidth().height(bodyHeight))
            } else {
                HistoryList(entries, selectedIndex, onEntryClick, onEntryDoubleClick, bodyHeight)
            }
        }
    }
}

/** The fold arrow, the title -- or the History and Web search tabs -- and Clear for the history. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PanelHeader(
    expanded: Boolean,
    tabs: Boolean,
    showWeb: Boolean,
    canClear: Boolean,
    onToggleExpanded: () -> Unit,
    onShowWeb: (Boolean) -> Unit,
    onClear: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .then(if (tabs) Modifier else Modifier.clickable(onClick = onToggleExpanded))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painterResource(if (expanded) IconRes.drawable.ic_arrow_down else IconRes.drawable.ic_arrow_up),
            contentDescription = null,
            modifier = Modifier.size(16.dp)
                .then(if (tabs) Modifier.clickable(onClick = onToggleExpanded) else Modifier),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (tabs) {
            Box(Modifier.padding(start = 6.dp)) {
                PaneTabRow {
                    PaneTab(stringResource(Res.string.bible_history), !showWeb) { onShowWeb(false) }
                    PaneTab(stringResource(Res.string.bible_web_search), showWeb) { onShowWeb(true) }
                }
            }
        } else {
            Text(
                text = stringResource(Res.string.bible_history),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 4.dp)
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        if (canClear) {
            TooltipArea(
                tooltip = {
                    Surface(
                        color = MaterialTheme.colorScheme.inverseSurface,
                        shape = MaterialTheme.shapes.extraSmall
                    ) {
                        Text(
                            stringResource(Res.string.bible_history_clear),
                            color = MaterialTheme.colorScheme.inverseOnSurface,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                },
                tooltipPlacement = TooltipPlacement.ComponentRect(
                    anchor = Alignment.BottomCenter,
                    offset = DpOffset(0.dp, 4.dp)
                )
            ) {
                KeyIconButton(onClick = onClear) {
                    Icon(
                        painter = painterResource(IconRes.drawable.ic_delete),
                        contentDescription = stringResource(Res.string.bible_history_clear),
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/** The verses shown this session, newest first; a click selects one, a double-click puts it live. */
@Composable
private fun HistoryList(
    entries: List<BibleViewModel.HistoryEntry>,
    selectedIndex: Int,
    onEntryClick: (Int) -> Unit,
    onEntryDoubleClick: (Int) -> Unit,
    height: Dp,
) {
    val historyListState = rememberLazyListState()
    LaunchedEffect(entries.size) { historyListState.scrollToItem(0) }
    val markerColor = MaterialTheme.semantic.marker
    Box(modifier = Modifier.fillMaxWidth().height(height)) {
        if (entries.isEmpty()) {
            Text(
                stringResource(Res.string.bible_history_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.Center),
            )
            return@Box
        }
        LazyColumn(state = historyListState, modifier = Modifier.fillMaxSize().padding(end = 8.dp)) {
            itemsIndexed(entries) { idx, entry ->
                Text(
                    text = buildAnnotatedString {
                        withStyle(
                            SpanStyle(
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        ) { append(entry.displayText) }
                        append("  ${entry.verseText}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    modifier = Modifier.fillMaxWidth()
                        .background(
                            if (idx == selectedIndex) MaterialTheme.colorScheme.surfaceVariant
                            else if (idx % 2 == 0) MaterialTheme.colorScheme.surface
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        )
                        .drawBehind {
                            if (idx == selectedIndex) {
                                drawRect(color = markerColor, size = Size(SELECTION_BAR_WIDTH, size.height))
                            }
                        }
                        .initialPassCombinedClickable(
                            onClick = { onEntryClick(idx) },
                            onDoubleClick = { onEntryDoubleClick(idx) }
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        VerticalScrollbar(
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
            adapter = rememberScrollbarAdapter(scrollState = historyListState)
        )
    }
}
