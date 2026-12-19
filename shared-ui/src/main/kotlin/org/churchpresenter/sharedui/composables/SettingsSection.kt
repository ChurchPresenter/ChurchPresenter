package org.churchpresenter.sharedui.composables

import org.churchpresenter.hosanna.composables.selection.SwitchControl
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.icons.generated.resources.Res
import org.churchpresenter.icons.generated.resources.ic_arrow_down
import org.churchpresenter.icons.generated.resources.ic_arrow_right
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.sharedui.guide.GuideTargets
import org.churchpresenter.sharedui.guide.guideTarget
import org.churchpresenter.theme.components.toggleRow
import org.churchpresenter.hosanna.composables.selection.minimumTouchTarget
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12

@Composable
fun SettingsSection(
    title: String,
    modifier: Modifier = Modifier,
    /** Trailing content for the header row, drawn at its right edge. */
    headerTrailing: (@Composable () -> Unit)? = null,
    /**
     * Lets the header collapse its body away.
     *
     * For panels that repeat a long block per item — a settings page with one section per Bible
     * translation is unreadable at four translations if all of them are open at once. Sections are
     * fixed open by default, which is every existing use.
     */
    collapsible: Boolean = false,
    expanded: Boolean = true,
    onExpandedChange: (Boolean) -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(AppTheme.shapes.control)
            .background(AppTheme.colors.surfaceContainer)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .background(AppTheme.colors.surfaceContainerHigh)
                .then(
                    if (collapsible) Modifier.clickable { onExpandedChange(!expanded) } else Modifier
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(AppTheme.colors.primary)
            )
            if (collapsible) {
                Icon(
                    painter = painterResource(
                        if (expanded) Res.drawable.ic_arrow_down else Res.drawable.ic_arrow_right
                    ),
                    contentDescription = null,
                    modifier = Modifier.padding(start = spacing06).size(14.dp),
                    tint = AppTheme.colors.onSurfaceVariant,
                )
            }
            Text(
                text = title,
                style = AppTheme.typography.subtitle,
                fontWeight = FontWeight.SemiBold,
                color = AppTheme.colors.onSurface,
                modifier = Modifier.padding(start = spacing08)
            )
            if (headerTrailing != null) {
                Spacer(Modifier.weight(1f))
                Box(modifier = Modifier.padding(end = spacing06)) { headerTrailing() }
            }
        }
        if (!collapsible || expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing12, vertical = spacing10),
                content = content
            )
        }
    }
}

/**
 * Drop needed to sit a top-aligned label on the centre line of the first control beside it: half the
 * difference between the shared 42.dp field height ([DropdownSettingsField], [ColorPickerField]) and
 * the 20.dp line box of `bodyMedium`.
 */
val SettingRowFirstControlOffset: Dp = (42.dp - 20.dp) / 2

@Composable
fun SettingRow(
    label: String,
    width: Dp = 120.dp,
    /** Centred suits the usual single control. Pass [Alignment.Top] when [content] is a tall stack,
     *  where a centred label floats halfway down the block instead of naming its first row. */
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    /** With [Alignment.Top], nudges the label down onto the first control's centre line rather than
     *  leaving it flush with the top edge. [SettingRowFirstControlOffset] fits a standard field. */
    labelTopPadding: Dp = 0.dp,
    content: @Composable () -> Unit
) = SettingRowBody(label, Modifier, width, verticalAlignment, labelTopPadding, content)

/**
 * A [SettingRow] labelled by the string [label], which also names it for Wick: the row is the guide
 * target `GuideTargets.settingsRow(label.key)`.
 */
@Composable
fun SettingRow(
    label: StringResource,
    width: Dp = 120.dp,
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    labelTopPadding: Dp = 0.dp,
    content: @Composable () -> Unit
) = SettingRowBody(
    stringResource(label),
    Modifier.guideTarget(GuideTargets.settingsRow(label.key)),
    width,
    verticalAlignment,
    labelTopPadding,
    content,
)

@Composable
private fun SettingRowBody(
    label: String,
    modifier: Modifier,
    width: Dp,
    verticalAlignment: Alignment.Vertical,
    labelTopPadding: Dp,
    content: @Composable () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = spacing06),
        horizontalArrangement = Arrangement.spacedBy(spacing08),
        verticalAlignment = verticalAlignment
    ) {
        Text(
            text = label,
            style = AppTheme.typography.body,
            color = AppTheme.colors.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.width(width).padding(top = labelTopPadding)
        )
        Box(modifier = Modifier.weight(1f)) {
            content()
        }
    }
}

/**
 * A [SettingRow] whose content is one switch: the label and the switch are a single toggle, so a
 * click on the label flips it and hovering the label lights the switch.
 */
@Composable
fun SettingSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    width: Dp = 120.dp,
) = SettingSwitchRowBody(label, Modifier, checked, onCheckedChange, width)

/**
 * A [SettingSwitchRow] labelled by the string [label], which also names it for Wick: the row is the
 * guide target `GuideTargets.settingsRow(label.key)`.
 */
@Composable
fun SettingSwitchRow(
    label: StringResource,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    width: Dp = 120.dp,
) = SettingSwitchRowBody(
    stringResource(label),
    Modifier.guideTarget(GuideTargets.settingsRow(label.key)),
    checked,
    onCheckedChange,
    width,
)

@Composable
private fun SettingSwitchRowBody(
    label: String,
    modifier: Modifier,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    width: Dp,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = spacing06),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.toggleRow(checked, onCheckedChange, interaction),
            horizontalArrangement = Arrangement.spacedBy(spacing08),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = AppTheme.typography.body,
                color = AppTheme.colors.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.width(width)
            )
            SwitchControl(
                checked = checked,
                onCheckedChange = null,
                interactionSource = interaction,
                modifier = Modifier.minimumTouchTarget(),
            )
        }
    }
}
