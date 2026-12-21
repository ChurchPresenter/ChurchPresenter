package org.churchpresenter.sharedui.composables

import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.field.Menu
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.interaction.menuItemClick
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.sharedui.models.ShortcutAction
import org.churchpresenter.sharedui.utils.LocalShortcuts
import org.churchpresenter.sharedui.utils.label
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.DefaultAppShapes
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10

private val ContextMenuWidth = 264.dp
private val ContextMenuMaxHeight = 640.dp
private val ContextMenuItemShape = DefaultAppShapes.row
private val ContextMenuChipShape = DefaultAppShapes.tile
private val ContextMenuBadgeShape = DefaultAppShapes.control

private const val CHIP_ALPHA_DARK = 0.22f
private const val CHIP_ALPHA_LIGHT = 0.13f
internal const val ITEM_HOVER_ALPHA = 0.07f
private const val DANGER_HOVER_ALPHA = 0.12f
private const val SHORTCUT_ALPHA = 0.75f

@Composable
@ReadOnlyComposable
internal fun chipColor(accent: Color): Color =
    accent.copy(alpha = if (AppTheme.colors.isDark) CHIP_ALPHA_DARK else CHIP_ALPHA_LIGHT)

/**
 * A right-click menu: an optional header naming what was clicked, then [ContextMenuItem]s. The
 * toolbar and tab-bar dropdowns open the same container with [ToggleMenuItem]s and their own [width].
 */
@Composable
fun ContextMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    offset: DpOffset = DpOffset.Zero,
    header: (@Composable () -> Unit)? = null,
    width: Dp = ContextMenuWidth,
    /** Where the menu starts to scroll; the window still bounds it where that is shorter. */
    maxHeight: Dp = ContextMenuMaxHeight,
    content: @Composable ColumnScope.() -> Unit,
) {
    Menu(
        expanded = expanded,
        onDismiss = onDismissRequest,
        width = width,
        maxHeight = maxHeight,
        offset = offset,
    ) {
        if (header != null) {
            header()
            HorizontalDivider(
                modifier = Modifier.padding(start = spacing04, end = spacing04, bottom = spacing04),
                color = AppTheme.colors.outlineVariant,
            )
        }
        content()
    }
}

@Composable
fun ContextMenuHeader(badge: String, title: String, subtitle: String, accent: Color) {
    Row(
        // Starts where the items' icon boxes do (their 6dp), so the badge sits in line with them.
        modifier = Modifier.fillMaxWidth().padding(
            start = spacing06,
            end = spacing10,
            top = spacing02,
            bottom = spacing10,
        ),
        horizontalArrangement = Arrangement.spacedBy(spacing10),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // No badge, no box: a song without a number shows only its title.
        if (badge.isNotBlank()) {
            Box(
                modifier = Modifier.size(30.dp).clip(ContextMenuBadgeShape).background(chipColor(accent)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    badge,
                    style = AppTheme.typography.captionSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = AppTheme.typography.bodyBold,
                color = AppTheme.colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotEmpty()) {
                Text(
                    subtitle,
                    style = AppTheme.typography.captionSmall,
                    color = AppTheme.colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun ContextMenuItem(
    label: String,
    icon: Painter,
    accent: Color,
    onClick: () -> Unit,
    shortcut: String? = null,
    emphasized: Boolean = false,
    danger: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val scheme = AppTheme.colors
    val iconColor = if (danger) scheme.error else accent
    val hoverColor = if (danger) {
        scheme.error.copy(alpha = DANGER_HOVER_ALPHA)
    } else {
        scheme.onSurface.copy(alpha = ITEM_HOVER_ALPHA)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp)
            .clip(ContextMenuItemShape)
            .background(if (hovered) hoverColor else Color.Transparent)
            .hoverable(interaction)
            .menuItemClick(interactionSource = interaction, wash = false, onClick = onClick)
            .padding(start = spacing06, end = spacing08),
        horizontalArrangement = Arrangement.spacedBy(spacing10),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(26.dp).clip(ContextMenuChipShape).background(chipColor(iconColor)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp), tint = iconColor)
        }
        Text(
            label,
            modifier = Modifier.weight(1f),
            style = AppTheme.typography.body,
            fontWeight = if (emphasized) FontWeight.Bold else FontWeight.Medium,
            color = if (danger) scheme.error else scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (shortcut != null) {
            Text(
                shortcut,
                style = AppTheme.typography.captionSmall,
                fontFamily = AppTheme.typography.code.fontFamily,
                color = scheme.onSurfaceVariant.copy(alpha = SHORTCUT_ALPHA),
                maxLines = 1,
            )
        }
    }
}

@Composable
fun ContextMenuDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = spacing04, vertical = spacing04),
        color = AppTheme.colors.outlineVariant,
    )
}

/** The first key bound to [action], as the menu shows it beside the item, or null when unbound. */
@Composable
fun contextMenuShortcut(action: ShortcutAction): String? =
    LocalShortcuts.current.chordsFor(action).firstOrNull()?.label()
