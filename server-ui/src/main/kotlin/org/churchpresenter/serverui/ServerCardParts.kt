package org.churchpresenter.serverui

import org.churchpresenter.hosanna.composables.interaction.tabSelect
import org.churchpresenter.hosanna.composables.selection.SwitchControl
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.churchpresenter.theme.components.toggleRow
import org.churchpresenter.theme.keyboardFocusRing
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing01
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16

// The Server page's cards: one shell -- a tinted chip, the title, a line under it and the header's
// own controls -- and the rows the cards are built from.

/**
 * A Server-page card. [titleExtra] sits beside the title (a status pill, a count), [actions] at the
 * header's right; [content] is the body, under a rule.
 */
@Composable
internal fun ServerSettingsCard(
    icon: ImageVector,
    tint: Color,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    titleExtra: @Composable RowScope.() -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = AppTheme.shapes.panel
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(AppTheme.colors.surfaceContainer, shape)
            .border(1.dp, AppTheme.colors.outlineVariant, shape),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(
                start = spacing16, end = spacing12, top = spacing12, bottom = spacing12,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing12),
        ) {
            IconChip(icon, tint, size = 36.dp, iconSize = 18.dp)
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing08),
                ) {
                    Text(title, style = AppTheme.typography.title, fontWeight = FontWeight.Bold)
                    titleExtra()
                }
                DimText(description)
            }
            actions()
        }
        HorizontalDivider(color = AppTheme.colors.outlineVariant)
        content()
    }
}

/** A part of a card's body, padded to line up with the header. */
@Composable
internal fun CardBlock(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = spacing16, vertical = spacing12),
        verticalArrangement = Arrangement.spacedBy(spacing10),
        content = content,
    )
}

/** A setting that is a switch: its name and what it does, the switch at the right; [extra] while it is on. */
@Composable
internal fun ColumnScope.SwitchBlock(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    extra: @Composable ColumnScope.() -> Unit = {},
) {
    HorizontalDivider(color = AppTheme.colors.outlineVariant)
    CardBlock(modifier) {
        val interaction = remember { MutableInteractionSource() }
        Row(
            modifier = Modifier.fillMaxWidth().toggleRow(checked, onCheckedChange, interaction),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing12),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = AppTheme.typography.body, fontWeight = FontWeight.SemiBold)
                DimText(description)
            }
            SwitchControl(checked = checked, onCheckedChange = null, interactionSource = interaction)
        }
        if (checked) extra()
    }
}

/**
 * Two keys joined into one: [first] and, after a hairline, [second] -- "Go Live | + Key". [secondName]
 * is what a screen reader calls the second, whose own label is only its half of the phrase.
 */
@Composable
internal fun SplitKey(
    first: String,
    onFirst: () -> Unit,
    second: String,
    secondName: String,
    onSecond: () -> Unit,
) {
    val shape = AppTheme.shapes.control
    Row(
        modifier = Modifier
            .height(28.dp)
            .clip(shape)
            .border(1.dp, AppTheme.colors.outlineVariant, shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SplitHalf(first, onFirst)
        Box(Modifier.width(1.dp).fillMaxHeight().background(AppTheme.colors.outlineVariant))
        SplitHalf(second, onSecond, Modifier.semantics { contentDescription = secondName })
    }
}

@Composable
private fun SplitHalf(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    StandardButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        hierarchy = ButtonHierarchy.Secondary,
        intent = ButtonIntent.Neutral,
    )
}

/** One tab of a card's tab row: icon, label and count, underlined while selected. */
@Composable
internal fun CardTab(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    count: Int,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    val primary = AppTheme.colors.primary
    val ink = if (selected) AppTheme.colors.onSurface else AppTheme.colors.onSurfaceVariant
    // As wide as its own label: the underline fills the tab, not the row.
    Column(
        modifier = Modifier
            .width(IntrinsicSize.Max)
            .keyboardFocusRing(AppTheme.shapes.chip)
            .tabSelect(selected = selected, role = Role.Tab, onClick = onSelect),
    ) {
        Row(
            modifier = Modifier.height(38.dp).padding(horizontal = spacing12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing06),
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(14.dp))
            Text(label, style = AppTheme.typography.label, color = ink)
            Box(
                modifier = Modifier
                    .background(
                        if (selected) {
                            primary.copy(alpha = COUNT_ALPHA)
                        } else {
                            AppTheme.colors.surfaceContainerHighest
                        },
                        CircleShape,
                    )
                    .padding(horizontal = spacing06, vertical = spacing01),
            ) {
                Text(
                    count.toString(),
                    fontSize = AppTheme.typography.captionSmall.fontSize,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) primary else AppTheme.colors.onSurfaceVariant,
                )
            }
        }
        Box(
            Modifier.fillMaxWidth().height(2.dp).background(if (selected) primary else Color.Transparent),
        )
    }
}

private const val COUNT_ALPHA = 0.18f
