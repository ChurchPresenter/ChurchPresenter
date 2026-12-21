package org.churchpresenter.bibletab

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_close
import org.churchpresenter.icons.generated.resources.ic_link
import org.churchpresenter.icons.generated.resources.ic_playlist_add
import org.churchpresenter.sharedui.composables.BibleListRowShape
import org.churchpresenter.sharedui.composables.bibleListCard
import org.churchpresenter.sharedui.composables.bibleRowColors
import org.churchpresenter.sharedui.composables.initialPassClickable
import org.churchpresenter.sharedui.composables.initialPassCombinedClickable
import org.churchpresenter.sharedui.composables.rememberRowHover
import org.churchpresenter.sharedui.composables.rowPad
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.add_to_schedule
import org.churchpresenter.strings.generated.resources.bible_cross_references_close
import org.churchpresenter.strings.generated.resources.bible_cross_references_dismiss_hint
import org.churchpresenter.strings.generated.resources.bible_cross_references_keep_open
import org.churchpresenter.strings.generated.resources.bible_cross_references_none
import org.churchpresenter.strings.generated.resources.bible_cross_references_often_next
import org.churchpresenter.strings.generated.resources.bible_cross_references_passage
import org.churchpresenter.strings.generated.resources.bible_cross_references_source_count
import org.churchpresenter.strings.generated.resources.bible_cross_references_title
import org.churchpresenter.strings.generated.resources.chapter
import org.churchpresenter.strings.generated.resources.close
import org.churchpresenter.strings.generated.resources.verse
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing01
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing24
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes

private val CROSS_REF_POPOVER_WIDTH = 380.dp

private val CROSS_REF_POPOVER_MAX_HEIGHT = 420.dp

internal data class CrossRefRow(
    val bookId: Int,
    val chapter: Int,
    val verse: Int,
    val endVerse: Int?,

    val learned: Boolean,

    val label: String,

    val preview: String,

    val available: Boolean,

    val count: Int = 0,
)

internal fun crossRefRow(spec: CrossRefRowSpec): CrossRefRow {
    val moduleRefFor = spec.moduleRefFor
    val fallbackAbbreviations = spec.fallbackAbbreviations
    val bookId = spec.bookId
    val chapter = spec.chapter
    val verse = spec.verse
    val endVerse = spec.endVerse
    val learned = spec.learned
    val count = spec.count
    val moduleRef = moduleRefFor(bookId, chapter, verse)
    val abbreviation = moduleRef?.abbreviation
        ?: fallbackAbbreviations.getOrNull(bookId - 1).orEmpty()
    return CrossRefRow(
        bookId = bookId,
        chapter = chapter,
        verse = verse,
        endVerse = endVerse,
        learned = learned,

        label = formatCrossRefLabel(
            abbreviation,
            moduleRef?.chapter ?: chapter,
            moduleRef?.verse ?: verse,
            endVerse,
        ),
        preview = moduleRef?.text.orEmpty(),
        available = moduleRef != null,
        count = count,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CrossReferenceCard(
    row: CrossRefRow,
    selected: Boolean,
    onClick: () -> Unit,
    onDoubleClick: () -> Unit,
    onAddToSchedule: () -> Unit,

    showLearnedDot: Boolean = row.learned,
) {
    val (hover, hovered) = rememberRowHover()
    val colors = bibleRowColors(selected, hovered)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing06, vertical = rowPad(spacing01))
            .clip(BibleListRowShape)
            .background(colors.background)
            .hoverable(hover),
        verticalAlignment = Alignment.Top,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .then(
                    if (row.available) {
                        Modifier.initialPassCombinedClickable(
                            onClick = onClick,
                            onDoubleClick = onDoubleClick,
                        )
                    } else {
                        Modifier
                    },
                )
                .padding(
                    start = rowPad(spacing08),
                    top = rowPad(spacing06),
                    bottom = rowPad(spacing06),
                    end = spacing04,
                ),
            verticalArrangement = Arrangement.spacedBy(rowPad(spacing02)),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing06),
            ) {
                if (showLearnedDot) {
                    Box(
                        modifier = Modifier.size(4.dp)
                            .background(AppTheme.colors.secondary, CircleShape),
                    )
                }
                Text(
                    text = row.label,
                    style = AppTheme.typography.captionBold,
                    color = if (row.available) {
                        AppTheme.colors.primary
                    } else {
                        AppTheme.colors.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (row.count > 0) {
                    Text(
                        text = stringResource(Res.string.bible_cross_references_source_count, row.count),
                        style = AppTheme.typography.captionSmall,
                        color = AppTheme.colors.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            if (row.preview.isNotEmpty()) {
                Text(
                    text = row.preview,
                    style = AppTheme.typography.caption,
                    color = AppTheme.colors.onSurfaceVariant,
                )
            }
        }
        if (row.available) {
            val addStr = stringResource(Res.string.add_to_schedule)
            Box(modifier = Modifier.padding(top = spacing04, end = spacing04)) {
                CrossRefActionButton(
                    painter = painterResource(IconRes.drawable.ic_playlist_add),
                    tooltipText = addStr,
                    contentDescription = "$addStr ${row.label}",
                    tint = AppTheme.colors.secondary,
                    onClick = onAddToSchedule,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CrossRefActionButton(
    tooltipText: String,
    tint: Color,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    painter: Painter? = null,

    contentDescription: String = tooltipText,
) {
    Tooltip(text = tooltipText) {
        Box(
            modifier = Modifier.size(22.dp)
                .clip(AppTheme.shapes.chip)
                .initialPassClickable(onClick),
            contentAlignment = Alignment.Center,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(13.dp), tint = tint)
            } else if (painter != null) {
                Icon(painter, contentDescription = contentDescription, modifier = Modifier.size(13.dp), tint = tint)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CrossReferencePanel(
    rows: List<CrossRefRow>,
    selectedIndex: Int,
    onClick: (Int) -> Unit,
    onDoubleClick: (Int) -> Unit,
    onAddToSchedule: (Int) -> Unit,
    onClose: () -> Unit,

    passageSpan: String?,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val firstLearned = rows.indexOfFirst { it.learned }

    Column(modifier = modifier.bibleListCard()) {
        CrossReferenceHeader(

            title = passageSpan?.let { stringResource(Res.string.bible_cross_references_passage, it) }
                ?: stringResource(Res.string.bible_cross_references_title),
            onClose = onClose,
            closeTooltip = stringResource(Res.string.bible_cross_references_close),
        )

        if (rows.isEmpty()) {
            CrossReferenceEmptyState(modifier = Modifier.fillMaxSize())
            return@Column
        }

        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().padding(top = spacing04, bottom = spacing04, end = spacing08),
            ) {
                itemsIndexed(rows) { idx, row ->
                    if (idx == firstLearned) {
                        Text(
                            text = stringResource(Res.string.bible_cross_references_often_next),
                            style = AppTheme.typography.captionSmall,
                            color = AppTheme.colors.onSurfaceVariant,
                            modifier = Modifier.padding(start = spacing12, top = spacing02, bottom = spacing02),
                        )
                    }
                    CrossReferenceCard(
                        row = row,
                        selected = idx == selectedIndex,
                        onClick = { onClick(idx) },
                        onDoubleClick = { onDoubleClick(idx) },
                        onAddToSchedule = { onAddToSchedule(idx) },
                    )
                }
            }
            VerticalScrollbar(
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                adapter = rememberScrollbarAdapter(scrollState = listState),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CrossReferenceHeader(
    title: String,
    onClose: () -> Unit,
    closeTooltip: String,
    onDock: (() -> Unit)? = null,
    dockTooltip: String = "",
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(
            start = spacing10,
            end = spacing06,
            top = spacing04,
            bottom = spacing04,
        ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing06),
    ) {
        Icon(
            painter = painterResource(IconRes.drawable.ic_link),
            contentDescription = null,
            modifier = Modifier.size(13.dp),
            tint = AppTheme.colors.primary,
        )
        Text(
            text = title,
            style = AppTheme.typography.captionSemiBold,
            color = AppTheme.colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (onDock != null) {
            CrossRefActionButton(
                painter = painterResource(IconRes.drawable.ic_link),
                tooltipText = dockTooltip,
                tint = AppTheme.colors.onSurfaceVariant,
                onClick = onDock,
            )
        }
        CrossRefActionButton(
            painter = painterResource(IconRes.drawable.ic_close),
            tooltipText = closeTooltip,
            tint = AppTheme.colors.onSurfaceVariant,
            onClick = onClose,
        )
    }
}

@Composable
private fun CrossReferenceEmptyState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(spacing24),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing08, Alignment.CenterVertically),
    ) {
        Icon(
            painter = painterResource(IconRes.drawable.ic_link),
            contentDescription = null,
            modifier = Modifier.size(22.dp),
            tint = AppTheme.colors.onSurfaceVariant.copy(alpha = 0.35f),
        )
        Text(
            text = stringResource(Res.string.bible_cross_references_none),
            style = AppTheme.typography.caption,
            color = AppTheme.colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun CrossReferencePopover(
    title: String,
    rows: List<CrossRefRow>,
    onDismiss: () -> Unit,
    onDock: () -> Unit,
    onOpen: (CrossRefRow) -> Unit,
    onGoLive: (CrossRefRow) -> Unit,
    onAddToSchedule: (CrossRefRow) -> Unit,
) {
    Popup(
        popupPositionProvider = remember { CrossRefPopoverPosition },
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Panel(
            shape = AppTheme.shapes.panel,
            color = AppTheme.colors.surface,
            tonalElevation = 6.dp,
            shadowElevation = 16.dp,
            border = BorderStroke(1.dp, AppTheme.colors.outlineVariant),
        ) {
            Column(modifier = Modifier.width(CROSS_REF_POPOVER_WIDTH)) {
                CrossReferenceHeader(
                    title = title,
                    onClose = onDismiss,
                    closeTooltip = stringResource(Res.string.close),
                    onDock = onDock,
                    dockTooltip = stringResource(Res.string.bible_cross_references_keep_open),
                )
                HorizontalDivider(color = AppTheme.colors.outlineVariant)
                if (rows.isEmpty()) {
                    CrossReferenceEmptyState(modifier = Modifier.fillMaxWidth().height(110.dp))
                } else {
                    val scrollState = rememberScrollState()
                    // The same scrollbar the docked panel has, so a long list says there is more.
                    Box(Modifier.heightIn(max = CROSS_REF_POPOVER_MAX_HEIGHT)) {
                        Column(
                            modifier = Modifier
                                .verticalScroll(scrollState)
                                .padding(vertical = spacing04),
                        ) {
                            rows.forEach { row ->
                                CrossReferenceCard(
                                    row = row,
                                    selected = false,
                                    onClick = { onOpen(row) },
                                    onDoubleClick = { onGoLive(row) },
                                    onAddToSchedule = { onAddToSchedule(row) },
                                )
                            }
                        }
                        // A box the list's own size, so the bar is as tall as the list and no wider than itself.
                        Box(Modifier.matchParentSize()) {
                            VerticalScrollbar(
                                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                                adapter = rememberScrollbarAdapter(scrollState),
                            )
                        }
                    }
                }
                HorizontalDivider(color = AppTheme.colors.outlineVariant)
                Text(
                    text = stringResource(Res.string.bible_cross_references_dismiss_hint),
                    style = AppTheme.typography.captionSmall,
                    color = AppTheme.colors.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.padding(horizontal = spacing10, vertical = spacing04),
                )
            }
        }
    }
}

internal object CrossRefPopoverPosition : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val gap = 6
        val x = (anchorBounds.right - popupContentSize.width)
            .coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
        val below = anchorBounds.bottom + gap
        val y = if (below + popupContentSize.height <= windowSize.height) {
            below
        } else {
            (anchorBounds.top - gap - popupContentSize.height)
                .coerceIn(0, (windowSize.height - popupContentSize.height).coerceAtLeast(0))
        }
        return IntOffset(x, y)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CrossRefChip(
    count: Int,
    active: Boolean,
    tooltipText: String,
    onClick: () -> Unit,
) {
    val accent = if (active) {
        AppTheme.colors.primary
    } else {
        AppTheme.colors.onSurfaceVariant.copy(alpha = 0.6f)
    }
    Tooltip(text = tooltipText) {
        Row(
            modifier = Modifier
                .height(19.dp)
                .background(
                    if (active) AppTheme.colors.primaryContainer else Color.Transparent,
                    AppTheme.shapes.card,
                )
                .border(
                    1.dp,
                    if (active) AppTheme.colors.primary else AppTheme.colors.outlineVariant,
                    AppTheme.shapes.card,
                )
                .initialPassClickable(onClick)
                .padding(horizontal = spacing06),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing02),
        ) {
            Icon(
                painter = painterResource(IconRes.drawable.ic_link),
                contentDescription = tooltipText,
                modifier = Modifier.size(9.dp),
                tint = accent,
            )
            Text(
                text = count.toString(),
                style = AppTheme.typography.captionSmall.copy(fontSize = AppTheme.typography.micro.fontSize),
                color = accent,
                maxLines = 1,
            )
        }
    }
}

/** Which reference [crossRefRow] builds a row for, and how its book is abbreviated. */
internal data class CrossRefRowSpec(
    val moduleRefFor: (bookId: Int, chapter: Int, verse: Int) -> BibleViewModel.ModuleRef?,
    val fallbackAbbreviations: List<String>,
    val bookId: Int,
    val chapter: Int,
    val verse: Int,
    val endVerse: Int?,
    val learned: Boolean = false,
    val count: Int = 0,
)
