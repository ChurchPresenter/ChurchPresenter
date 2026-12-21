package org.churchpresenter.dialogs

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.list.ListRow
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.sharedui.models.ShortcutScope
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing08

/** Wide enough for "Presentation Tab" at the rail's text size without ellipsis. */
private val RAIL_WIDTH = 178.dp

/**
 * One entry in the rail.
 *
 * [scope] is null for the mouse section, which is the one category with no bindings behind it —
 * pointer gestures are hand-written rows, not registry entries, so there is no scope to name them.
 */
internal data class ShortcutCategory(
    val scope: ShortcutScope?,
    val title: String,
    val count: Int,
    val hasConflict: Boolean,
)

/**
 * The category picker down the left of the shortcuts dialog.
 *
 * The dialog used to draw every category at once in one long scroll, which meant ~45 rows between
 * the Menus heading and the Canvas one and no way to see what a tab answers to without hunting.
 * Selecting a category here narrows the list to it; searching ignores the selection and spans all
 * of them, which is why a searched row carries its category as a tag.
 *
 * The dot marks a category holding a binding that collides with another — the same conflicts the
 * toolbar counts, placed where you can see which part of the app they are in.
 */
@Composable
internal fun ShortcutCategoryRail(
    categories: List<ShortcutCategory>,
    selected: ShortcutScope?,
    enabled: Boolean,
    onSelect: (ShortcutScope?) -> Unit,
) {
    val colors = AppTheme.colors
    val scroll = rememberScrollState()
    Box(
        modifier = Modifier
            .width(RAIL_WIDTH)
            .fillMaxHeight()
            .background(colors.surfaceVariant.copy(alpha = 0.25f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(horizontal = spacing08, vertical = spacing08),
            verticalArrangement = Arrangement.spacedBy(spacing02),
        ) {
            categories.forEach { category ->
                // Dimmed rather than hidden while a filter spans every category: the counts are still
                // worth reading, and a rail that emptied itself mid-search would be jarring.
                val active = enabled && category.scope == selected
                ShortcutCategoryItem(
                    category = category,
                    active = active,
                    muted = !enabled,
                    onClick = { onSelect(category.scope) },
                )
            }
        }
        VerticalScrollbar(
            adapter = rememberScrollbarAdapter(scroll),
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
        )
    }
}

@Composable
private fun ShortcutCategoryItem(
    category: ShortcutCategory,
    active: Boolean,
    muted: Boolean,
    onClick: () -> Unit,
) {
    val colors = AppTheme.colors
    ListRow(
        headline = category.title,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (muted) MUTED_ALPHA else 1f)
            .testTag(shortcutCategoryTag(category.scope)),
        trailing = {
            if (category.hasConflict) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(colors.error, AppTheme.shapes.badge),
                )
            }
            Text(
                text = category.count.toString(),
                style = AppTheme.typography.captionSmall,
                color = colors.onSurfaceVariant,
            )
        },
        selected = active,
    )
}

/** A rail dimmed while a filter spans every category: still readable, plainly not the selection. */
private const val MUTED_ALPHA = 0.6f
