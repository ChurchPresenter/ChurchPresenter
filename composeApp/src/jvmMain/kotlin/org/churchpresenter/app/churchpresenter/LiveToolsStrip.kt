package org.churchpresenter.app.churchpresenter

import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.foundation.Image
import org.churchpresenter.hosanna.composables.interaction.buttonClick
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.hoverable
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.churchpresenter.dialogs.LiveTool
import org.churchpresenter.dialogs.LiveToolChip
import org.churchpresenter.sharedui.composables.ConditionalTooltipArea
import org.churchpresenter.theme.elevationPalette
import org.churchpresenter.theme.keyboardFocusRing
import org.churchpresenter.theme.raised
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.DefaultAppShapes

/** Whether the live tools show their names beside their chips -- only where the sidebar has room. */
internal val LocalLiveToolLabels = compositionLocalOf { false }

/** The live tools' raised strip: one key holding every tool, so they read as one set. */
@Composable
internal fun LiveToolStrip(content: @Composable RowScope.() -> Unit) {
    val palette = elevationPalette()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing02),
        modifier = Modifier
            .raised(STRIP_SHAPE, palette.key, palette, moves = false, lift = 1.dp)
            .padding(spacing04),
        content = content,
    )
}

/** The hairline in the strip between the tools that open a dialog and the ones that act on air. */
private val CHIP_SIZE = 26.dp
private val CHIP_ICON_SIZE = 14.dp

@Composable
internal fun LiveToolDivider() {
    Box(
        Modifier
            .padding(horizontal = spacing04)
            .width(1.dp)
            .height(22.dp)
            .background(AppTheme.colors.outlineVariant),
    )
}

/**
 * One tool in the strip: its colored chip, and its name where there is room -- otherwise the name
 * is the tooltip. [onAir] reddens the chip while what it puts up is up; [selected] lights a toggle.
 * Without [chip], the icon stands alone in the tool's color, with no box behind it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
@Suppress("LongParameterList")
internal fun LiveToolButton(
    tool: LiveTool,
    painter: Painter,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onAir: Boolean = false,
    selected: Boolean? = null,
    chip: Boolean = true,
) {
    val showLabel = LocalLiveToolLabels.current
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val on = selected == true
    val accent = AppTheme.colors.primary
    val background = when {
        on && hovered -> accent.copy(alpha = SELECTED_HOVER_ALPHA)
        on -> accent.copy(alpha = SELECTED_ALPHA)
        hovered -> AppTheme.colors.onSurface.copy(alpha = HOVER_ALPHA)
        else -> Color.Transparent
    }
    val button: @Composable () -> Unit = {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing06),
            modifier = modifier
                .height(BUTTON_HEIGHT)
                .keyboardFocusRing(BUTTON_SHAPE)
                .clip(BUTTON_SHAPE)
                .background(background)
                .hoverable(interaction)
                .buttonClick(interactionSource = interaction, wash = false, role = Role.Button, onClick = onClick)
                .semantics {
                    contentDescription = label
                    if (selected != null) this.selected = on
                }
                .padding(start = spacing06, end = if (showLabel) spacing10 else spacing06),
        ) {
            if (chip) {
                LiveToolChip(tool, painter, onAir = onAir)
            } else {
                Box(Modifier.size(CHIP_SIZE), contentAlignment = Alignment.Center) {
                    Image(
                        painter,
                        contentDescription = null,
                        modifier = Modifier.size(CHIP_ICON_SIZE),
                        colorFilter = ColorFilter.tint(tool.tint.icon),
                    )
                }
            }
            if (showLabel) {
                Text(
                    label,
                    fontSize = AppTheme.typography.caption.fontSize,
                    fontWeight = FontWeight.SemiBold,
                    color = if (on) accent else AppTheme.colors.onSurface,
                    maxLines = 1,
                )
            }
        }
    }
    if (showLabel) {
        button()
    } else {
        ConditionalTooltipArea(tooltip = { ToolTooltip(label) }) { button() }
    }
}

@Composable
private fun ToolTooltip(text: String) {
    Panel(
        color = AppTheme.colors.inverseSurface,
        shape = AppTheme.shapes.xs,
        tonalElevation = 4.dp,
    ) {
        Text(
            text = text,
            color = AppTheme.colors.inverseOnSurface,
            style = AppTheme.typography.caption,
            modifier = Modifier.padding(horizontal = spacing08, vertical = spacing04),
        )
    }
}

private val STRIP_SHAPE = DefaultAppShapes.l
private val BUTTON_SHAPE = DefaultAppShapes.m
private val BUTTON_HEIGHT = 38.dp
private const val HOVER_ALPHA = 0.06f
private const val SELECTED_ALPHA = 0.14f
private const val SELECTED_HOVER_ALPHA = 0.2f
