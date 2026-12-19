package org.churchpresenter.bibletab

import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing01
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing16
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.TooltipPlacement
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.CircleShape
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.churchpresenter.bible.bibleTitles
import org.churchpresenter.settings.BibleTranslationSettings
import org.churchpresenter.sharedui.composables.BibleListRowShape
import org.churchpresenter.sharedui.composables.DragHandle
import org.churchpresenter.sharedui.composables.bibleListCard
import org.churchpresenter.sharedui.composables.bibleRowColors
import org.churchpresenter.sharedui.composables.rememberRowHover
import org.churchpresenter.sharedui.composables.rowPad
import org.churchpresenter.sharedui.composables.rowSpan
import org.churchpresenter.sharedui.utils.bibleFilesIn
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.bible_list_empty
import org.churchpresenter.strings.generated.resources.bible_list_row_hint
import org.churchpresenter.strings.generated.resources.bible_list_scanning
import org.churchpresenter.strings.generated.resources.bible_list_target_hint
import org.churchpresenter.strings.generated.resources.bible_list_target_place
import org.churchpresenter.strings.generated.resources.bible_list_target_primary
import org.churchpresenter.strings.generated.resources.bible_list_target_secondary
import org.churchpresenter.strings.generated.resources.bible_list_title
import org.churchpresenter.theme.components.RaisedFilterChip
import org.jetbrains.compose.resources.stringResource

/**
 * The Bibles card beside the books: every installed Bible, and a double-click puts one on screen.
 *
 * The chips above the list choose which place a double-click fills -- the primary, the secondary,
 * and so on down the stack. Filling it goes through [onShowBible], which writes the stack; the tab
 * reloads on that and sends the verse already selected again, so whatever is live switches to the
 * new Bible straight away.
 */
@Composable
internal fun BibleVersionsCard(
    storageDirectory: String,
    stack: List<BibleTranslationSettings>,
    onShowBible: (place: Int, fileName: String, goLive: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    // The headers are read once per folder; renames and the stack are applied over them in memory.
    val scanned by produceState<Pair<List<String>, Map<String, String>>?>(null, storageDirectory) {
        value = withContext(Dispatchers.IO) {
            val files = bibleFilesIn(storageDirectory)
            files to bibleTitles(storageDirectory, files)
        }
    }
    val entries = remember(scanned, stack) {
        scanned?.let { (files, titles) -> bibleListEntries(files, titles, stack) }
    }
    // Up to two places to fill, or as many as the stack has beyond that; a stack of one still
    // offers the secondary place, which adds it.
    val placeCount = maxOf(2, stack.size)
    var target by rememberSaveable { mutableStateOf(0) }
    if (target >= placeCount) target = 0

    Column(modifier = modifier.bibleListCard()) {
        Box(
            Modifier.fillMaxWidth().height(BIBLE_HEADER_HEIGHT).padding(start = spacing16, end = spacing10),
            contentAlignment = Alignment.CenterStart,
        ) {
            BibleListHeaderLabel(stringResource(Res.string.bible_list_title))
        }
        PlaceChips(placeCount, target, onTargetChange = { target = it })
        Spacer(Modifier.height(6.dp))
        when {
            entries == null -> ListNotice(stringResource(Res.string.bible_list_scanning))
            entries.isEmpty() -> ListNotice(stringResource(Res.string.bible_list_empty))
            else -> BibleVersionRows(entries, target, placeLabel(target), onShowBible)
        }
    }
}

@Composable
private fun placeLabel(place: Int): String = when (place) {
    0 -> stringResource(Res.string.bible_list_target_primary)
    1 -> stringResource(Res.string.bible_list_target_secondary)
    else -> stringResource(Res.string.bible_list_target_place, place + 1)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlaceChips(placeCount: Int, target: Int, onTargetChange: (Int) -> Unit) {
    TooltipArea(
        tooltip = { ListTooltip(stringResource(Res.string.bible_list_target_hint)) },
        tooltipPlacement = TooltipPlacement.ComponentRect(Alignment.BottomCenter, offset = DpOffset(0.dp, 4.dp)),
    ) {
        // Numbered, so every place fits on one line however many the stack has.
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = spacing10),
            horizontalArrangement = Arrangement.spacedBy(spacing04),
        ) {
            repeat(placeCount) { place ->
                RaisedFilterChip(
                    selected = place == target,
                    onClick = { onTargetChange(place) },
                    label = {
                        Text((place + 1).toString(), style = AppTheme.typography.captionSmall)
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BibleVersionRows(
    entries: List<BibleListEntry>,
    target: Int,
    targetLabel: String,
    onShowBible: (place: Int, fileName: String, goLive: Boolean) -> Unit,
) {
    val listState = rememberLazyListState()
    var highlighted by remember { mutableStateOf<String?>(null) }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = spacing06, end = spacing10, bottom = spacing08),
            verticalArrangement = Arrangement.spacedBy(rowPad(spacing02)),
        ) {
            items(entries, key = { it.fileName }) { entry ->
                val (hover, hovered) = rememberRowHover()
                val inTarget = entry.place == target
                val colors = bibleRowColors(selected = inTarget || entry.fileName == highlighted, hovered = hovered)
                TooltipArea(
                    tooltip = { ListTooltip(stringResource(Res.string.bible_list_row_hint, entry.name, targetLabel)) },
                    delayMillis = TOOLTIP_DELAY_MS,
                    tooltipPlacement = TooltipPlacement.CursorPoint(offset = DpOffset(0.dp, 16.dp)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = rowSpan(32.dp))
                            .clip(BibleListRowShape)
                            .background(colors.background)
                            .hoverable(hover)
                            .combinedClickable(
                                interactionSource = hover,
                                indication = null,
                                // A click previews the Bible in the browsing panes; a double-click puts
                                // the selected verse on screen in it.
                                onClick = {
                                    highlighted = entry.fileName
                                    onShowBible(target, entry.fileName, false)
                                },
                                onDoubleClick = {
                                    highlighted = null
                                    onShowBible(target, entry.fileName, true)
                                },
                            )
                            .padding(horizontal = rowPad(spacing10)),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = entry.name,
                            style = AppTheme.typography.body,
                            fontWeight = if (entry.place != null) FontWeight.SemiBold else FontWeight.Medium,
                            color = colors.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        entry.place?.let { PlaceBadge(it) }
                    }
                }
            }
        }
        VerticalScrollbar(
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
            adapter = rememberScrollbarAdapter(listState),
        )
    }
}

/** The place a shown Bible holds -- 1 for the primary, 2 for the secondary. */
@Composable
private fun PlaceBadge(place: Int) {
    Panel(
        shape = CircleShape,
        color = if (place == 0) AppTheme.colors.primary else AppTheme.colors.tertiary,
        contentColor = if (place == 0) AppTheme.colors.onPrimary else AppTheme.colors.onTertiary,
        modifier = Modifier.padding(start = spacing06),
    ) {
        Text(
            text = (place + 1).toString(),
            style = AppTheme.typography.captionSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = spacing06, vertical = spacing01),
        )
    }
}

@Composable
private fun ListNotice(text: String) {
    Text(
        text = text,
        style = AppTheme.typography.caption,
        color = AppTheme.colors.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = spacing16, vertical = spacing08),
    )
}

@Composable
private fun ListTooltip(text: String) {
    Panel(color = AppTheme.colors.inverseSurface, shape = AppTheme.shapes.xs) {
        Text(
            text,
            color = AppTheme.colors.inverseOnSurface,
            modifier = Modifier.padding(horizontal = spacing08, vertical = spacing04),
            style = AppTheme.typography.caption,
        )
    }
}

/** The Bibles card's width, and the drag handle beside it, as the book card has. */
@Composable
internal fun BibleVersionsColumn(
    storageDirectory: String,
    stack: List<BibleTranslationSettings>,
    onShowBible: (place: Int, fileName: String, goLive: Boolean) -> Unit,
) {
    val density = LocalDensity.current
    var widthDp by rememberSaveable { mutableStateOf(BIBLE_LIST_WIDTH_DP) }
    BibleVersionsCard(
        storageDirectory = storageDirectory,
        stack = stack,
        onShowBible = onShowBible,
        modifier = Modifier.width(widthDp.dp).fillMaxHeight(),
    )
    DragHandle(onDragEnd = {}) { amountPx ->
        widthDp = (widthDp + amountPx / density.density).coerceIn(BIBLE_LIST_MIN_DP, BIBLE_LIST_MAX_DP)
    }
}

private const val TOOLTIP_DELAY_MS = 900
private const val BIBLE_LIST_WIDTH_DP = 190f
private const val BIBLE_LIST_MIN_DP = 120f
private const val BIBLE_LIST_MAX_DP = 360f
