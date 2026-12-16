package org.churchpresenter.sharedui.composables

import org.churchpresenter.settings.PanelLayout

/** Where a dragged panel lands, relative to the panel it is dropped on. */
enum class DockZone { LEFT, RIGHT, TOP, BOTTOM }

/** The share of a panel's width at either side that drops beside it rather than above or below. */
private const val SIDE_ZONE = 0.25f

/** The smallest share a stacked panel or a stretching column can be squeezed to. */
private const val MIN_SHARE = 0.15f

private const val HALF_HEIGHT = 0.5f

/** Which [DockZone] a point falls in, given as fractions (0..1) of the panel's width and height. */
fun dockZone(x: Float, y: Float): DockZone = when {
    x < SIDE_ZONE -> DockZone.LEFT
    x > 1f - SIDE_ZONE -> DockZone.RIGHT
    y < HALF_HEIGHT -> DockZone.TOP
    else -> DockZone.BOTTOM
}

/**
 * Where a panel goes the first time a layout meets it: stacked under the panel [under], when that
 * one is placed, taking [height] as its share of the stack; otherwise in a column of its own.
 */
data class DockPlacement(val under: String? = null, val height: Float = 1f)

/**
 * This layout with every id in [available] placed: the saved columns as they are (ids not shown
 * right now kept, so they come back where they were), and each id they do not name yet where its
 * [placements] entry puts it, or else in a column of its own after them, in [available]'s order.
 */
fun PanelLayout.resolved(
    available: List<String>,
    placements: Map<String, DockPlacement> = emptyMap(),
): PanelLayout {
    val seen = mutableSetOf<String>()
    val placed = columns.map { col -> col.filter { seen.add(it) }.toMutableList() }
        .filter { it.isNotEmpty() }.toMutableList()
    val shares = heights.toMutableMap()
    for (id in available.filter { it !in seen }) {
        val placement = placements[id]
        val stack = placement?.under?.let { under -> placed.firstOrNull { under in it } }
        if (stack == null) {
            placed += mutableListOf(id)
        } else {
            stack.add(stack.indexOf(placement.under) + 1, id)
            shares.putIfAbsent(id, placement.height)
        }
    }
    return copy(columns = placed.map { it.toList() }, heights = shares)
}

/** The columns to draw: only ids in [shown], minus the popped-out ones when [floatingShown]. */
fun PanelLayout.visibleColumns(shown: Set<String>, floatingShown: Boolean): List<List<String>> =
    columns.map { col -> col.filter { it in shown && !(floatingShown && it in floating) } }
        .filter { it.isNotEmpty() }

/** This layout with [id] taken out of wherever it is, and any column it leaves empty dropped. */
fun PanelLayout.without(id: String): PanelLayout = copy(
    columns = columns.map { col -> col - id }.filter { it.isNotEmpty() },
    floating = floating - id,
    heights = heights - id,
    widths = widths - id,
)

/** This layout with [id] added as a new column on the right; unchanged if it is already there. */
fun PanelLayout.withAdded(id: String): PanelLayout =
    if (columns.any { id in it }) this else copy(columns = columns + listOf(listOf(id)))

/** [id] moved next to [target], on its [zone] side; unchanged when dropped on itself. */
fun PanelLayout.moved(id: String, target: String, zone: DockZone): PanelLayout {
    if (id == target || columns.none { id in it } || columns.none { target in it }) return this
    val rest = columns.map { col -> col - id }
    val col = rest.indexOfFirst { target in it }
    val next = rest.toMutableList()
    when (zone) {
        DockZone.LEFT -> next.add(col, listOf(id))
        DockZone.RIGHT -> next.add(col + 1, listOf(id))
        DockZone.TOP, DockZone.BOTTOM -> {
            val stack = rest[col].toMutableList()
            val at = stack.indexOf(target) + if (zone == DockZone.BOTTOM) 1 else 0
            stack.add(at, id)
            next[col] = stack
        }
    }
    return copy(columns = next.filter { it.isNotEmpty() })
}

/** [id] popped out ([out] true) or docked back. */
fun PanelLayout.withFloating(id: String, out: Boolean): PanelLayout =
    copy(floating = if (out) (floating + id).distinct() else floating - id)

/**
 * The boundary between [above] and [below], two neighbours in one stack, moved by [fraction] of
 * the stack's height (positive is down). Each keeps at least a small share.
 */
fun PanelLayout.resizedStack(stack: List<String>, above: String, below: String, fraction: Float): PanelLayout =
    copy(heights = heights + shifted(stack.associateWith { heights[it] ?: 1f }, above, below, fraction))

/** The boundary between two stretching columns, keyed by their top panels, moved by [fraction]. */
fun PanelLayout.resizedColumns(tops: List<String>, left: String, right: String, fraction: Float): PanelLayout =
    copy(widths = widths + shifted(tops.associateWith { widths[it] ?: 1f }, left, right, fraction))

private fun shifted(shares: Map<String, Float>, grow: String, shrink: String, fraction: Float): Map<String, Float> {
    val total = shares.values.sum()
    val a = shares.getValue(grow)
    val b = shares.getValue(shrink)
    val min = MIN_SHARE * total / shares.size
    val low = min - a
    val high = b - min
    if (low > high) return emptyMap()
    val moved = (fraction * total).coerceIn(low, high)
    return mapOf(grow to a + moved, shrink to b - moved)
}
