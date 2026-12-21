@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.ui.ExperimentalComposeUiApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package org.churchpresenter.songs

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondary
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_arrow_down
import org.churchpresenter.icons.generated.resources.ic_arrow_up
import org.churchpresenter.icons.generated.resources.ic_playlist_add
import org.churchpresenter.icons.generated.resources.ic_star
import org.churchpresenter.settings.SongColumnId
import org.churchpresenter.sharedui.composables.DragHandle
import org.churchpresenter.sharedui.guide.GuideTargets
import org.churchpresenter.sharedui.guide.guideTarget
import org.churchpresenter.strings.generated.resources.filter
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.keyboardFocusRing
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.jetbrains.compose.resources.painterResource
import org.churchpresenter.icons.generated.resources.Res as IconRes

/**
 * The column header row: sortable, resizable and reorderable cells that scroll with the list, the
 * columns button, and the right-click column menu.
 */
@Composable
internal fun SongListScope.SongTableHeader(
    hScrollState: ScrollState,
    contentMinWidthDp: Dp,
    allColLabels: Map<String, String>,
) {
    // Held here rather than in `columns`: each toggle saves settings, which rebuilds `columns`, and
    // the menu would close after every item.
    var showMenu by remember { mutableStateOf(false) }
    var menuOffset by remember { mutableStateOf(DpOffset.Zero) }
    var showColumnsMenu by remember { mutableStateOf(false) }
    // Column header row — scrolls horizontally with the song list
    // Wrapped in a Box so the right-click DropdownMenu can anchor here
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.type == PointerEventType.Press &&
                            event.button?.isSecondary == true
                        ) {
                            val pos = event.changes.firstOrNull()?.position
                            if (pos != null) menuOffset = with(density) { DpOffset(pos.x.toDp(), pos.y.toDp()) }
                            showMenu = true
                        }
                    }
                }
            },
    ) {
        Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .horizontalScroll(hScrollState),
            ) {
                Row(
                    modifier = Modifier
                        .width(contentMinWidthDp)
                        .fillMaxHeight()
                        .padding(start = spacing06, end = spacing08),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    visibleCols.forEach { colId ->
                        SongHeaderCell(colId, allColLabels)
                    }
                }
            } // end inner scrollable header Box
        } // end header Row

        SongColumnsButton(
            allColLabels,
            showColumnsMenu,
            { showColumnsMenu = it },
            Modifier.align(Alignment.CenterEnd),
        )

        SongColumnsContextMenu(allColLabels, showMenu, menuOffset) { showMenu = false }
    } // end outer header Box (right-click + dropdown wrapper)
}

@Composable
private fun SongListScope.SongHeaderCell(colId: String, colHeaderLabels: Map<String, String>) {
    val isBeingDragged = colId == columns.draggingId
    val sk = sortKey(colId)
    val isSortable = sk.isNotEmpty() && colId != SongColumnId.ADD_TO_SCHEDULE
    val isSorted = isSortable && currentSortColumn == sk
    val reorderDragMod = columnReorderDrag(colId)
    val cellColor = when {
        isBeingDragged -> AppTheme.colors.primary
        isSorted -> AppTheme.colors.primary
        else -> AppTheme.colors.onSurfaceVariant
    }
    val cellBg = if (isSorted) {
        AppTheme.colors.primaryContainer.copy(alpha = 0.4f)
    } else {
        Color.Transparent
    }

    if (colId in actionCols) {
        SongActionHeaderCell(colId, colHeaderLabels[colId], sk, isSortable, isSorted, cellBg, cellColor, reorderDragMod)
    } else {
        SongDataHeaderCell(colId, colHeaderLabels, sk, isSortable, isSorted, cellBg, cellColor, reorderDragMod)
    }
}

/** Dragging a header cell sideways moves its column. */
private fun SongListScope.columnReorderDrag(colId: String): Modifier = Modifier.pointerInput(colId) {
    detectHorizontalDragGestures(
        onDragEnd = {
            val vc = columns.order.filter { it !in columns.hidden }
            val newVisIdx = computeNewIdx(colId, columns.dragAccumX, vc)
            val targetId = vc.getOrNull(newVisIdx)
            if (targetId != null) {
                val reordered = moveColumn(columns.order, colId, targetId)
                if (reordered !== columns.order) {
                    columns.order = reordered
                    onSaveColumnOrder()
                }
            }
            columns.draggingId = null
            columns.dragAccumX = 0f
        },
        onDragCancel = {
            columns.draggingId = null
            columns.dragAccumX = 0f
        },
    ) { _, amount ->
        if (columns.draggingId != colId) {
            columns.draggingId = colId
            columns.dragAccumX = 0f
        }
        columns.dragAccumX += amount
    }
}

/** Action column: an icon header, and no resize handle. */
@Composable
private fun SongListScope.SongActionHeaderCell(
    colId: String,
    label: String?,
    sk: String,
    isSortable: Boolean,
    isSorted: Boolean,
    cellBg: Color,
    cellColor: Color,
    reorderDragMod: Modifier,
) {
    Box(
        modifier = Modifier
            .width(with(density) { colWidth(colId).toDp() })
            .fillMaxHeight()
            .padding(start = spacing04, top = spacing04, bottom = spacing04)
            .background(cellBg, shape = AppTheme.shapes.xs)
            .then(
                if (isSortable) {
                    Modifier.keyboardFocusRing(AppTheme.shapes.xs).clickable { onSortChange(sk) }
                } else {
                    Modifier
                },
            )
            // A sortable header is named for its column, as the data columns' text names theirs.
            .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier)
            .then(reorderDragMod)
            .then(
                if (colId == SongColumnId.FAVORITES) Modifier.guideTarget(GuideTargets.SONG_FAVORITES) else Modifier,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            // The cell carries the column's name; the icon only draws it.
            Icon(
                painter = painterResource(
                    if (colId == SongColumnId.FAVORITES) {
                        IconRes.drawable.ic_star
                    } else {
                        IconRes.drawable.ic_playlist_add
                    },
                ),
                contentDescription = null,
                modifier = Modifier.size(13.dp),
                tint = cellColor,
            )
            if (isSorted) {
                Icon(
                    painter = painterResource(
                        if (currentSortAscending) IconRes.drawable.ic_arrow_up else IconRes.drawable.ic_arrow_down,
                    ),
                    contentDescription = null,
                    modifier = Modifier.size(8.dp),
                    tint = cellColor,
                )
            }
        }
    }
}

/** Data column: a text label and a resize handle. */
@Composable
private fun SongListScope.SongDataHeaderCell(
    colId: String,
    colHeaderLabels: Map<String, String>,
    sk: String,
    isSortable: Boolean,
    isSorted: Boolean,
    cellBg: Color,
    cellColor: Color,
    reorderDragMod: Modifier,
) {
    Box(
        modifier = Modifier
            .width(with(density) { colWidth(colId).toDp() })
            .fillMaxHeight()
            .padding(vertical = spacing04)
            .background(cellBg, shape = AppTheme.shapes.xs)
            .then(
                if (isSortable) {
                    Modifier.keyboardFocusRing(AppTheme.shapes.xs).clickable { onSortChange(sk) }
                } else {
                    Modifier
                },
            )
            .then(reorderDragMod),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = spacing08),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = colHeaderLabels[colId] ?: colId,
                style = AppTheme.typography.captionSemiBold,
                color = cellColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (isSorted) {
                Icon(
                    painter = painterResource(
                        if (currentSortAscending) IconRes.drawable.ic_arrow_up else IconRes.drawable.ic_arrow_down,
                    ),
                    contentDescription = null,
                    modifier = Modifier.size(10.dp),
                    tint = cellColor,
                )
            }
        }
    }
    DragHandle(
        colId = colId,
        onDrag = { setColWidth(colId, colWidth(colId) + it) },
        onDragEnd = onSaveColumnWidths,
    )
}
