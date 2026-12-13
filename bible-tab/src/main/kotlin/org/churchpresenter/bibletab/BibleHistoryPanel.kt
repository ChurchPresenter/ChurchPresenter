package org.churchpresenter.bibletab

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.TooltipPlacement
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import org.churchpresenter.icons.generated.resources.ic_close
import org.churchpresenter.icons.generated.resources.ic_delete
import org.churchpresenter.sharedui.composables.bibleListCard
import org.churchpresenter.sharedui.composables.initialPassCombinedClickable
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.bible_history
import org.churchpresenter.strings.generated.resources.bible_history_clear
import org.churchpresenter.strings.generated.resources.bible_history_empty
import org.churchpresenter.strings.generated.resources.bible_panel_hide
import org.churchpresenter.theme.components.KeyIconButton
import org.churchpresenter.theme.semantic
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes

private const val SELECTION_BAR_WIDTH = 4f

/**
 * The History panel: the verses shown this session, newest first, under a heading of its own so
 * the panel can be dragged by it like the Book and Chapter columns. A click selects a verse, a
 * double-click puts it live, Clear empties the list and the X hides the panel.
 */
@Composable
internal fun BibleHistoryPanel(
    entries: List<BibleViewModel.HistoryEntry>,
    selectedIndex: Int,
    onClear: () -> Unit,
    onEntryClick: (Int) -> Unit,
    onEntryDoubleClick: (Int) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.bibleListCard()) {
        Row(
            modifier = Modifier.fillMaxWidth().height(BIBLE_HEADER_HEIGHT).padding(start = 16.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BibleListHeaderLabel(stringResource(Res.string.bible_history))
            Spacer(modifier = Modifier.weight(1f))
            if (entries.isNotEmpty()) {
                PanelHeadingButton(IconRes.drawable.ic_delete, stringResource(Res.string.bible_history_clear), onClear)
            }
            PanelCloseButton(onClose)
        }
        HistoryList(entries, selectedIndex, onEntryClick, onEntryDoubleClick, Modifier.weight(1f).fillMaxWidth())
    }
}

/** An icon button in a panel heading, named by [label] for its tooltip and for screen readers. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PanelHeadingButton(icon: DrawableResource, label: String, onClick: () -> Unit) {
    TooltipArea(
        tooltip = {
            Surface(
                color = MaterialTheme.colorScheme.inverseSurface,
                shape = MaterialTheme.shapes.extraSmall
            ) {
                Text(
                    label,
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
        KeyIconButton(onClick = onClick) {
            Icon(
                painter = painterResource(icon),
                contentDescription = label,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** The heading's X: takes the panel off the tab until Options brings it back. */
@Composable
internal fun PanelCloseButton(onClose: () -> Unit) =
    PanelHeadingButton(IconRes.drawable.ic_close, stringResource(Res.string.bible_panel_hide), onClose)

/** The verses shown this session, newest first; a click selects one, a double-click puts it live. */
@Composable
private fun HistoryList(
    entries: List<BibleViewModel.HistoryEntry>,
    selectedIndex: Int,
    onEntryClick: (Int) -> Unit,
    onEntryDoubleClick: (Int) -> Unit,
    modifier: Modifier,
) {
    val historyListState = rememberLazyListState()
    LaunchedEffect(entries.size) { historyListState.scrollToItem(0) }
    val markerColor = MaterialTheme.semantic.marker
    Box(modifier = modifier) {
        if (entries.isEmpty()) {
            Text(
                stringResource(Res.string.bible_history_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 12.dp),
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
