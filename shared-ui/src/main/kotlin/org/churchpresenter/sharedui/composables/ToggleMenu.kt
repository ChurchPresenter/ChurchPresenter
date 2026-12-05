package org.churchpresenter.sharedui.composables

import org.churchpresenter.hosanna.composables.interaction.menuItemToggle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.toggle_menu_always
import org.churchpresenter.strings.generated.resources.toggle_menu_count
import org.churchpresenter.strings.generated.resources.toggle_menu_show_all
import org.churchpresenter.theme.DefaultAppShapes
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.theme.AppTheme

private val ToggleItemShape = DefaultAppShapes.control
private val ToggleChipShape = DefaultAppShapes.chip
private val ToggleBoxShape = DefaultAppShapes.swatch
private val ShowAllShape = DefaultAppShapes.chip

/** An item that is off keeps its place but steps back: dimmed icon, quieter label. */
private const val OFF_ICON_ALPHA = 0.45f
private const val DISABLED_ALPHA = 0.38f

/** The small uppercase caption over a group in a toggle menu ("Icon size", "Buttons", "Tabs"). */
@Composable
fun ToggleMenuSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier = modifier,
        style = AppTheme.typography.captionSmall,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 0.1.em,
        color = AppTheme.colors.onSurfaceVariant,
        maxLines = 1,
    )
}

/**
 * The line over a list of [ToggleMenuItem]s: what the list is, how many of it are shown, and a
 * Show all link while anything is hidden.
 */
@Composable
fun ToggleMenuHeader(title: String, shown: Int, total: Int, onShowAll: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().height(32.dp).padding(start = 8.dp, end = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ToggleMenuSectionLabel(title, modifier = Modifier.weight(1f))
        Text(
            stringResource(Res.string.toggle_menu_count, shown, total),
            style = AppTheme.typography.captionSmall,
            color = AppTheme.colors.onSurfaceVariant,
            maxLines = 1,
        )
        if (shown < total) {
            val interaction = remember { MutableInteractionSource() }
            val hovered by interaction.collectIsHoveredAsState()
            Text(
                stringResource(Res.string.toggle_menu_show_all),
                modifier = Modifier
                    .clip(ShowAllShape)
                    .background(
                        if (hovered) AppTheme.colors.onSurface.copy(alpha = ITEM_HOVER_ALPHA)
                        else Color.Transparent
                    )
                    .hoverable(interaction)
                    .clickable(interactionSource = interaction, indication = null, onClick = onShowAll)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                style = AppTheme.typography.captionSmall,
                fontWeight = FontWeight.Bold,
                color = AppTheme.colors.primary,
                maxLines = 1,
            )
        }
    }
}

/**
 * One thing a toggle menu shows or hides: its own icon on the left, so the list reads as the
 * buttons themselves, and a check on the right. [icon] is optional — the tab list has none.
 *
 * A [locked] item can't be hidden, so it reads as always shown, with a lock in place of the check,
 * rather than as a greyed-out check that looks broken.
 */
@Composable
fun ToggleMenuItem(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: Painter? = null,
    accent: Color = AppTheme.colors.primary,
    enabled: Boolean = true,
    locked: Boolean = false,
) {
    val toggleEnabled = enabled && !locked
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val scheme = AppTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(32.dp)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .clip(ToggleItemShape)
            .background(
                if (hovered && toggleEnabled) scheme.onSurface.copy(alpha = ITEM_HOVER_ALPHA) else Color.Transparent
            )
            .hoverable(interaction, enabled = toggleEnabled)
            .menuItemToggle(
                value = checked,
                interactionSource = interaction,
                wash = false,
                enabled = toggleEnabled,
                role = Role.Checkbox,
                onValueChange = onCheckedChange,
            )
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .alpha(if (checked) 1f else OFF_ICON_ALPHA)
                    .clip(ToggleChipShape)
                    .background(chipColor(accent)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(13.dp), tint = accent)
            }
        }
        Text(
            label,
            modifier = Modifier.weight(1f),
            style = AppTheme.typography.body,
            fontWeight = FontWeight.Medium,
            color = if (checked) scheme.onSurface else scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (locked) ToggleMenuLock() else ToggleMenuCheck(checked)
    }
}

@Composable
private fun ToggleMenuLock() {
    val tint = AppTheme.colors.onSurfaceVariant
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(Res.string.toggle_menu_always),
            style = AppTheme.typography.captionSmall,
            color = tint,
            maxLines = 1,
        )
        // As wide as the check it stands in for, so the labels above and below line up.
        Box(modifier = Modifier.size(18.dp), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(13.dp), tint = tint)
        }
    }
}

@Composable
private fun ToggleMenuCheck(checked: Boolean) {
    val scheme = AppTheme.colors
    Box(
        modifier = Modifier
            .size(18.dp)
            .clip(ToggleBoxShape)
            .background(if (checked) scheme.primary else Color.Transparent)
            .border(
                BorderStroke(1.5.dp, if (checked) scheme.primary else scheme.outline),
                ToggleBoxShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            Icon(
                Icons.Default.Check,
                contentDescription = null,
                modifier = Modifier.size(13.dp),
                tint = scheme.onPrimary,
            )
        }
    }
}
