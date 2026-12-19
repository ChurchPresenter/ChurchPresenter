package org.churchpresenter.signage.tab

import org.churchpresenter.hosanna.composables.interaction.toggleRow
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.field.DropdownTrigger
import org.churchpresenter.hosanna.composables.field.MenuItem
import org.churchpresenter.hosanna.composables.selection.SwitchControl
import org.churchpresenter.hosanna.composables.field.Menu
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.theme.keyboardFocusRing
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing01
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12

/**
 * A signage dialog's title: [kind]'s tile (or [icon] on [tint]), the title, and a line under it on
 * what the dialog is for.
 */
@Composable
internal fun SignageDialogTitle(
    title: String,
    hint: String? = null,
    /** A longer explanation, behind an ⓘ beside the title. */
    info: String? = null,
    kind: TileKind = TileKind.SCREEN,
    tint: KindTint = tintOf(kind),
    icon: ImageVector = iconOf(kind),
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing12)) {
        Box(
            modifier = Modifier.size(38.dp).background(tint.tile, AppTheme.shapes.l),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint.icon, modifier = Modifier.size(19.dp))
        }
        Column(Modifier.weight(1f, fill = false)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = AppTheme.typography.headline, fontWeight = FontWeight.Bold)
                if (info != null) {
                    Spacer(Modifier.size(6.dp))
                    InfoHint(info)
                }
            }
            if (hint != null) {
                Text(
                    hint,
                    style = AppTheme.typography.caption,
                    color = AppTheme.colors.onSurfaceVariant,
                    modifier = Modifier.padding(top = spacing02),
                )
            }
        }
    }
}

/** A field's caption, above its box, as the design draws every one; [info] behind an ⓘ beside it. */
@Composable
internal fun FieldCaption(text: String, modifier: Modifier = Modifier, info: String? = null) {
    Row(modifier = modifier.padding(bottom = spacing06), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text,
            style = AppTheme.typography.captionStrong,
            fontWeight = FontWeight.SemiBold,
            color = AppTheme.colors.onSurfaceVariant,
        )
        if (info != null) {
            Spacer(Modifier.size(4.dp))
            InfoHint(info)
        }
    }
}

/**
 * A switch with its [title] and, behind an ⓘ beside the title, what it does: the app's labelled switch
 * (the whole row toggles it) with the long explanation out of the way.
 */
@Composable
internal fun InfoSwitch(
    title: String,
    info: String?,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().toggleRow(
            interactionSource = remember { MutableInteractionSource() },
            wash = false,
            value = checked,
            role = Role.Switch,
            onValueChange = onChange,
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = AppTheme.typography.body, fontWeight = FontWeight.SemiBold)
        if (info != null) {
            Spacer(Modifier.size(6.dp))
            InfoHint(info)
        }
        Spacer(Modifier.weight(1f).size(12.dp))
        SwitchControl(checked = checked, onCheckedChange = null)
    }
}

/**
 * A small ⓘ that shows [text] as a tooltip on hover, so a long explanation is there when wanted and
 * out of the way when not. It is a Tab stop, and a screen reader reads [text] as its name.
 */
@Composable
internal fun InfoHint(text: String, modifier: Modifier = Modifier) {
    Tooltip(text = text) {
        val shape = CircleShape
        Icon(
            Icons.Outlined.Info,
            contentDescription = text,
            tint = AppTheme.colors.outline,
            modifier = modifier.size(20.dp).keyboardFocusRing(shape).clip(shape).focusable().padding(spacing02),
        )
    }
}

/**
 * One of a few choices side by side, as a tile: a radio ring (or [leading]), its [title] and a line on
 * what it means; edged and washed in the accent when [selected].
 */
@Composable
internal fun ChoiceTile(
    selected: Boolean,
    onClick: () -> Unit,
    title: String,
    description: String?,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
) {
    val scheme = AppTheme.colors
    val shape = AppTheme.shapes.l
    val edge = if (selected) scheme.primary else scheme.outlineVariant
    Row(
        modifier = modifier
            .keyboardFocusRing(shape)
            .clip(shape)
            .background(
                if (selected) scheme.primary.copy(alpha = CHOICE_WASH) else scheme.onSurface.copy(alpha = PANEL_ALPHA),
            )
            .border(1.5.dp, edge, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = spacing12, vertical = spacing10),
        horizontalArrangement = Arrangement.spacedBy(spacing10),
    ) {
        if (leading != null) {
            leading()
        } else {
            Box(
                modifier = Modifier.padding(top = spacing02).size(16.dp).border(1.5.dp, edge, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) Spacer(Modifier.size(8.dp).background(scheme.primary, CircleShape))
            }
        }
        Column {
            Text(title, style = AppTheme.typography.body, fontWeight = FontWeight.SemiBold)
            if (description != null) {
                Text(
                    description,
                    style = AppTheme.typography.caption,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = spacing01),
                )
            }
        }
    }
}

/**
 * A compact dropdown: [leading] (a kind's tile, a colour), [value], and a chevron; its menu lists
 * [options], each with its own leading. [name] is what a screen reader says for it.
 */
@Composable
internal fun PickerField(
    value: String,
    name: String,
    options: List<PickerOption>,
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 36.dp,
    leading: (@Composable () -> Unit)? = null,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        DropdownTrigger(
            expanded = open,
            onClick = { open = true },
            modifier = Modifier.fillMaxWidth().height(height),
            name = "$name $value",
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing08),
            ) {
                leading?.invoke()
                Text(
                    value,
                    style = AppTheme.typography.body,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Menu(
            expanded = open,
            onDismiss = { open = false },
        ) {
            options.forEachIndexed { index, option ->
                MenuItem(
                    label = option.label,
                    leading = option.leading,
                    onClick = {
                        open = false
                        onPick(index)
                    },
                )
            }
        }
    }
}

/** One entry of a [PickerField]'s menu. */
internal class PickerOption(val label: String, val leading: (@Composable () -> Unit)? = null)

private const val CHOICE_WASH = 0.10f
private const val PANEL_ALPHA = 0.03f
