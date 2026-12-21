package org.churchpresenter.appsettings

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.SpaceBar
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.settings.TabLabelMargin
import org.churchpresenter.settings.TabLabelStyle
import org.churchpresenter.sharedui.composables.ConditionalTooltipArea
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.tab_label_margin_hint
import org.churchpresenter.strings.generated.resources.tab_label_margin_large
import org.churchpresenter.strings.generated.resources.tab_label_margin_normal
import org.churchpresenter.strings.generated.resources.tab_label_margin_normal_large
import org.churchpresenter.strings.generated.resources.tab_label_margin_small
import org.churchpresenter.strings.generated.resources.tab_label_margin_small_normal
import org.churchpresenter.strings.generated.resources.tab_label_style
import org.churchpresenter.strings.generated.resources.tab_label_style_button_hint
import org.churchpresenter.strings.generated.resources.tab_label_style_hint
import org.churchpresenter.strings.generated.resources.tab_label_style_icons
import org.churchpresenter.strings.generated.resources.tab_label_style_icons_and_text
import org.churchpresenter.strings.generated.resources.tab_label_style_text
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.jetbrains.compose.resources.stringResource

@Composable
private fun tabLabelStyleName(style: TabLabelStyle): String = when (style) {
    TabLabelStyle.TEXT -> stringResource(Res.string.tab_label_style_text)
    TabLabelStyle.ICONS_AND_TEXT -> stringResource(Res.string.tab_label_style_icons_and_text)
    TabLabelStyle.ICONS -> stringResource(Res.string.tab_label_style_icons)
}

@Composable
private fun tabLabelMarginName(margin: TabLabelMargin): String = when (margin) {
    TabLabelMargin.SMALL -> stringResource(Res.string.tab_label_margin_small)
    TabLabelMargin.SMALL_NORMAL -> stringResource(Res.string.tab_label_margin_small_normal)
    TabLabelMargin.NORMAL -> stringResource(Res.string.tab_label_margin_normal)
    TabLabelMargin.NORMAL_LARGE -> stringResource(Res.string.tab_label_margin_normal_large)
    TabLabelMargin.LARGE -> stringResource(Res.string.tab_label_margin_large)
}

private fun tabLabelStyleIcon(style: TabLabelStyle): ImageVector = when (style) {
    TabLabelStyle.TEXT -> Icons.Filled.TextFields
    TabLabelStyle.ICONS_AND_TEXT -> Icons.AutoMirrored.Filled.Label
    TabLabelStyle.ICONS -> Icons.Filled.Category
}

/**
 * How the tab strips are labelled: two buttons stacked on the right, each showing its current choice
 * and moving to the next one on every press -- the label style above, the spacing below.
 */
@Composable
internal fun TabLabelsRow(
    style: TabLabelStyle,
    margin: TabLabelMargin,
    onStyleChange: (TabLabelStyle) -> Unit,
    onMarginChange: (TabLabelMargin) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = spacing10),
        horizontalArrangement = Arrangement.spacedBy(spacing12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(Res.string.tab_label_style),
                style = AppTheme.typography.body,
                color = AppTheme.colors.onSurface,
            )
            Text(
                text = stringResource(Res.string.tab_label_style_hint),
                style = AppTheme.typography.caption,
                color = AppTheme.colors.onSurfaceVariant,
                modifier = Modifier.padding(top = spacing02),
            )
        }
        // Max intrinsic width, so both buttons take the wider one's width and line up as a pair.
        Column(
            modifier = Modifier.width(IntrinsicSize.Max),
            verticalArrangement = Arrangement.spacedBy(spacing06),
        ) {
            CycleButton(
                icon = tabLabelStyleIcon(style),
                label = tabLabelStyleName(style),
                tooltip = stringResource(Res.string.tab_label_style_button_hint),
                onClick = { onStyleChange(style.next()) },
                modifier = Modifier.testTag("tab_label_style_button"),
            )
            CycleButton(
                icon = Icons.Filled.SpaceBar,
                label = tabLabelMarginName(margin),
                tooltip = stringResource(Res.string.tab_label_margin_hint),
                onClick = { onMarginChange(margin.next()) },
                modifier = Modifier.testTag("tab_spacing_button"),
            )
        }
    }
}

/** One of [TabLabelsRow]'s buttons: the current choice, with [tooltip] saying what a press does. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CycleButton(
    icon: ImageVector,
    label: String,
    tooltip: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ConditionalTooltipArea(
        tooltip = {
            Panel(
                color = AppTheme.colors.inverseSurface,
                shape = AppTheme.shapes.xs,
                tonalElevation = 4.dp,
            ) {
                Text(
                    text = tooltip,
                    color = AppTheme.colors.inverseOnSurface,
                    style = AppTheme.typography.caption,
                    modifier = Modifier.padding(horizontal = spacing08, vertical = spacing04),
                )
            }
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        StandardButton(
            text = label,
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            hierarchy = ButtonHierarchy.Secondary,
            intent = ButtonIntent.Neutral,
            icon = rememberVectorPainter(icon),
        )
    }
}
