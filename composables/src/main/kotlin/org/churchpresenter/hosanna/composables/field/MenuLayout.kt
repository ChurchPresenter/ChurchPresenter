package org.churchpresenter.hosanna.composables.field

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.defaults.MenuDefaults
import org.churchpresenter.hosanna.composables.model.MenuEntry
import org.churchpresenter.theme.AppTheme

/**
 * The menu's width: never narrower than the field ([fieldWidth]), and wide enough for its longest line —
 * a narrow field would otherwise cut every label longer than itself — up to [MenuDefaults.MaxGrowWidth].
 */
@Composable
internal fun rememberMenuWidth(entries: List<MenuEntry>, fieldWidth: Dp): Dp {
    val measurer = rememberTextMeasurer()
    val typography = AppTheme.typography
    val density = LocalDensity.current
    return remember(entries, fieldWidth, typography, density) {
        val widest = entries.filterIsInstance<MenuEntry.Item>().maxOfOrNull { item ->
            val label = measurer.measure(item.label, typography.bodySemiBold, maxLines = 1).size.width
            val count = item.count?.let { measurer.measure(it, typography.caption, maxLines = 1).size.width }
            with(density) { menuRowWidth(label.toDp(), count?.toDp()) }
        }
        maxOf(fieldWidth, minOf(widest ?: 0.dp, MenuDefaults.MaxGrowWidth))
    }
}

/**
 * How wide a menu must be for a row with a [label] this wide and, if it has one, a count badge whose
 * text is [count] wide.
 */
internal fun menuRowWidth(label: Dp, count: Dp?): Dp {
    val badge = count?.let { it + MenuDefaults.BadgePadding * 2 + MenuDefaults.Gap } ?: 0.dp
    val chrome = MenuDefaults.Gap + MenuDefaults.Check + MenuDefaults.RowPadding * 2 + MenuDefaults.Padding * 2
    return label + badge + chrome
}

/** Scrolls the menu only when the row a key moved to is out of view; a hovered row is already in view. */
internal suspend fun scrollIntoView(listState: LazyListState, index: Int, count: Int) {
    if (index !in 0 until count) return
    val visible = listState.layoutInfo.visibleItemsInfo
    val viewportEnd = listState.layoutInfo.viewportEndOffset
    val shown = visible.any { it.index == index && it.offset >= 0 && it.offset + it.size <= viewportEnd }
    if (!shown) listState.animateScrollToItem(index)
}
