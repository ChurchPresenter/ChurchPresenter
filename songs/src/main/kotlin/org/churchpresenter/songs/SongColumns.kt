package org.churchpresenter.songs

import org.churchpresenter.settings.SongColumnId
import org.churchpresenter.settings.utils.Constants
/**
 * Table-column configuration for the song list — which columns exist, in what order, how a drag
 * reorders them, and which sort key each drives. Pure list/string logic extracted from SongsTab so
 * the table-config decisions can be tested without the Compose table around them.
 */

/**
 * The columns available given how many songbooks are loaded and whether the add-to-schedule action is
 * wired: `"songbook"` only appears with more than one book, `"add_to_schedule"` only when the callback
 * is present.
 */
internal fun availableSongColumns(songbookCount: Int, hasAddToSchedule: Boolean): List<String> = buildList {
    add(SongColumnId.NUMBER)
    add(SongColumnId.ALIAS)
    add(SongColumnId.TITLE)
    if (songbookCount > 1) add(SongColumnId.SONGBOOK)
    add(SongColumnId.TUNE)
    add(SongColumnId.PLAY_COUNT)
    add(SongColumnId.AUTHOR)
    add(SongColumnId.COMPOSER)
    add(SongColumnId.ORDER)
    if (hasAddToSchedule) add(SongColumnId.ADD_TO_SCHEDULE)
    add(SongColumnId.FAVORITES)
}

/**
 * Reconciles a [saved] column order against the currently [available] columns: keeps the saved order
 * for columns that still exist, drops ones that no longer do, and puts each newly-available column
 * where it sits by default — straight after the column it follows in [available], or first when it
 * follows none. Falls back to [available] as-is when nothing was saved.
 */
internal fun mergeColumnOrder(saved: List<String>, available: List<String>): List<String> {
    if (saved.isEmpty()) return available
    val merged = saved.filter { it in available }.toMutableList()
    available.forEachIndexed { index, id ->
        if (id in merged) return@forEachIndexed
        val after = available.subList(0, index).lastOrNull { it in merged }
        merged.add(if (after == null) 0 else merged.indexOf(after) + 1, id)
    }
    return merged
}

/**
 * Moves [colId] to sit at [targetId]'s position within [order]. Returns [order] unchanged (same
 * reference) when either id is absent or they already share a position, so callers can detect a no-op
 * with `!==`.
 */
internal fun moveColumn(order: List<String>, colId: String, targetId: String): List<String> {
    val fromIdx = order.indexOf(colId)
    val toIdx = order.indexOf(targetId)
    if (fromIdx < 0 || toIdx < 0 || fromIdx == toIdx) return order
    val mutable = order.toMutableList()
    mutable.removeAt(fromIdx)
    mutable.add(toIdx.coerceIn(0, mutable.size), colId)
    return mutable
}

/** The sort key a column header drives, or `""` for a column that isn't sortable. */
internal fun songColumnSortKey(colId: String): String = when (colId) {
    SongColumnId.NUMBER -> Constants.SORT_NUMBER
    SongColumnId.ALIAS -> Constants.SORT_ALIAS
    SongColumnId.TITLE -> Constants.SORT_TITLE
    SongColumnId.SONGBOOK -> Constants.SORT_SONGBOOK
    SongColumnId.TUNE -> Constants.SORT_TUNE
    SongColumnId.PLAY_COUNT -> Constants.SORT_PLAY_COUNT
    SongColumnId.FAVORITES -> Constants.SORT_FAVORITES
    SongColumnId.AUTHOR -> Constants.SORT_AUTHOR
    SongColumnId.COMPOSER -> Constants.SORT_COMPOSER
    else -> ""
}

/**
 * The new index for a column being drag-reordered. Starting from [draggedId]'s slot in [visibleCols],
 * walks outward in the drag direction ([accumulatedDragPx] > 0 is rightward), advancing past each
 * neighbour once the drag has covered half of that column's width plus a handle. [columnWidthPx] gives
 * a column's pixel width and [handleWidthPx] the drag-handle width. Returns 0 if [draggedId] is absent.
 */
internal fun draggedColumnIndex(
    draggedId: String,
    accumulatedDragPx: Float,
    visibleCols: List<String>,
    columnWidthPx: (String) -> Float,
    handleWidthPx: Float,
): Int {
    val currentIdx = visibleCols.indexOf(draggedId)
    if (currentIdx < 0) return 0
    var remaining = accumulatedDragPx
    var newIdx = currentIdx
    if (remaining > 0f) {
        var i = currentIdx + 1
        while (i < visibleCols.size) {
            val w = columnWidthPx(visibleCols[i]) + handleWidthPx
            if (remaining >= w / 2f) {
                newIdx = i
                remaining -= w
            } else {
                break
            }
            i++
        }
    } else {
        var i = currentIdx - 1
        while (i >= 0) {
            val w = columnWidthPx(visibleCols[i]) + handleWidthPx
            if (-remaining >= w / 2f) {
                newIdx = i
                remaining += w
            } else {
                break
            }
            i--
        }
    }
    return newIdx
}
