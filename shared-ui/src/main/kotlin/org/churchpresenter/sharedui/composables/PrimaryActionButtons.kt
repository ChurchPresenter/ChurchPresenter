package org.churchpresenter.sharedui.composables

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Tv
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.interaction.iconClick
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.Res
import org.churchpresenter.icons.generated.resources.ic_playlist_add
import org.churchpresenter.sharedui.models.ShortcutAction
import org.churchpresenter.sharedui.utils.LocalShortcuts
import org.churchpresenter.sharedui.utils.label
import org.churchpresenter.strings.generated.resources.tooltip_with_shortcut
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.elevationPalette
import org.churchpresenter.theme.raised
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.strings.generated.resources.Res as StringsRes

private const val DIMMED_ALPHA = 0.5f

/**
 * Uniform action-row icon button used across every tab's primary action row
 * (Go Live, Add to Schedule, and their row-mates). Mirrors the LowerThird tab's look:
 * a 34dp raised key in its own color, with rounded corners and a hover tooltip.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ActionIconButton(
    onClick: () -> Unit,
    tooltipText: String,
    icon: ImageVector? = null,
    painter: Painter? = null,
    enabled: Boolean = true,
    containerColor: Color = AppTheme.colors.primary,
    contentColor: Color = AppTheme.colors.onPrimary,
    disabledContainerColor: Color = AppTheme.colors.outlineVariant,
    disabledContentColor: Color = AppTheme.colors.onSurface.copy(alpha = 0.38f),
    buttonSize: Dp = 34.dp,
    iconSize: Dp = 16.dp,
    modifier: Modifier = Modifier,
    tooltipContent: (@Composable () -> Unit)? = null,
    /** What the button is called to assistive technology; the tooltip's words unless they say more. */
    contentDescription: String = tooltipText,
) {
    ConditionalTooltipArea(
        tooltip = {
            Panel(
                color = AppTheme.colors.inverseSurface,
                shape = AppTheme.shapes.xs,
                tonalElevation = 4.dp,
            ) {
                if (tooltipContent != null) {
                    tooltipContent()
                } else {
                    Text(
                        text = tooltipText,
                        color = AppTheme.colors.inverseOnSurface,
                        style = AppTheme.typography.caption,
                        modifier = Modifier.padding(horizontal = spacing08, vertical = spacing04),
                    )
                }
            }
        },
    ) {
        val palette = elevationPalette()
        val shape = AppTheme.shapes.control
        val interaction = remember { MutableInteractionSource() }
        val hovered by interaction.collectIsHoveredAsState()
        val pressed by interaction.collectIsPressedAsState()
        val ink = if (enabled) contentColor else disabledContentColor
        Box(
            modifier = modifier
                .size(buttonSize)
                .then(
                    if (enabled) {
                        Modifier.raised(shape, palette.tinted(containerColor, contentColor), palette, pressed, hovered)
                    } else {
                        Modifier.clip(shape).background(disabledContainerColor)
                    },
                )
                .iconClick(
                    interactionSource = interaction,
                    wash = false,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = contentDescription, tint = ink, modifier = Modifier.size(iconSize))
            } else if (painter != null) {
                Icon(painter, contentDescription = contentDescription, tint = ink, modifier = Modifier.size(iconSize))
            }
        }
    }
}

/**
 * Uniform "Go Live" button — matches LowerThird's action row.
 *
 * [showsShortcut] adds the Go Live key to the tooltip ("Go Live (Enter)") on the tabs that answer
 * it; it follows a rebinding and drops out when the action is unbound.
 */
@Composable
fun GoLiveButton(
    onClick: () -> Unit,
    tooltipText: String,
    enabled: Boolean = true,
    dimmed: Boolean = false,
    showsShortcut: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val key = if (showsShortcut) LocalShortcuts.current.label(ShortcutAction.GO_LIVE) else ""
    val tooltip = if (key.isEmpty()) {
        tooltipText
    } else {
        stringResource(StringsRes.string.tooltip_with_shortcut, tooltipText, key)
    }
    ActionIconButton(
        onClick = onClick,
        tooltipText = tooltip,
        // Named without the key, which belongs to the tooltip: the button is still "Go Live".
        contentDescription = tooltipText,
        icon = Icons.Default.Tv,
        enabled = enabled,
        containerColor = AppTheme.colors.primary,
        contentColor = AppTheme.colors.onPrimary,
        modifier = if (dimmed) modifier.alpha(DIMMED_ALPHA) else modifier,
    )
}

/**
 * **Save preset** — sits to the left of [AddToScheduleButton] on the tabs whose item can be saved
 * for later: pictures, presentation, media, announcements and canvas. What it saves is the same
 * item Add to Schedule would add, kept in `presets.json` for the Calendar Manager to pick up.
 */
@Composable
fun SavePresetButton(
    onClick: () -> Unit,
    tooltipText: String,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    ActionIconButton(
        onClick = onClick,
        tooltipText = tooltipText,
        icon = Icons.Filled.BookmarkAdd,
        enabled = enabled,
        // Filled like its neighbours: surfaceVariant read as the disabled state next to them.
        containerColor = AppTheme.colors.tertiary,
        contentColor = AppTheme.colors.onTertiary,
        modifier = modifier,
    )
}

/** Uniform "Add to Schedule" button — matches LowerThird's action row. */
@Composable
fun AddToScheduleButton(
    onClick: () -> Unit,
    tooltipText: String,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    ActionIconButton(
        onClick = onClick,
        tooltipText = tooltipText,
        painter = painterResource(Res.drawable.ic_playlist_add),
        enabled = enabled,
        containerColor = AppTheme.colors.secondary,
        contentColor = AppTheme.colors.onSecondary,
        modifier = modifier,
    )
}
