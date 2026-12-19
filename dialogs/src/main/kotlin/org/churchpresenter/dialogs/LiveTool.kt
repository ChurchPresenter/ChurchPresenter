package org.churchpresenter.dialogs

import org.churchpresenter.hosanna.composables.model.IconTone
import org.churchpresenter.hosanna.composables.model.FlatIconButtonSize
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16
import org.churchpresenter.theme.spacing20
import org.churchpresenter.theme.StateAlpha
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.icons.generated.resources.ic_close
import org.churchpresenter.sharedui.composables.TooltipIconButton
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.close
import org.churchpresenter.theme.elevationPalette
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.theme.LiveToolPalette
import org.churchpresenter.theme.LiveToolTint
import org.churchpresenter.theme.LiveToolTints

/** The live tools, each with its own hue so Message, Props and Macros read as different things. */
enum class LiveTool(private val tints: LiveToolTints) {
    MESSAGE(LiveToolPalette.message),
    PROPS(LiveToolPalette.props),
    MACROS(LiveToolPalette.macros),
    CLEAR(LiveToolPalette.clear),
    PREVIEW(LiveToolPalette.preview),
    ;

    /** This tool's tint in the current theme. */
    val tint: LiveToolTint
        @Composable get() = if (elevationPalette().isDark) tints.dark else tints.light
}

/** A live tool's icon on its colored chip; [onAir] turns it the error red, for what is up now. */
@Composable
fun LiveToolChip(
    tool: LiveTool,
    painter: Painter,
    modifier: Modifier = Modifier,
    size: Dp = 26.dp,
    iconSize: Dp = 14.dp,
    onAir: Boolean = false,
) {
    val tint = if (onAir) LiveTool.CLEAR.tint.copy(icon = AppTheme.colors.error) else tool.tint
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(AppTheme.shapes.liveTool(size))
            .background(if (onAir) AppTheme.colors.error.copy(alpha = ON_AIR_CHIP_ALPHA) else tint.chip),
    ) {
        Image(
            painter,
            contentDescription = null,
            modifier = Modifier.size(iconSize),
            colorFilter = ColorFilter.tint(tint.icon),
        )
    }
}

/** A live tool dialog's head: the tool's chip, its name, what it is for in a line, and Close. */
@Composable
fun LiveToolDialogHeader(tool: LiveTool, painter: Painter, title: String, purpose: String, onClose: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing12),
        modifier = Modifier.fillMaxWidth().padding(start = spacing20, end = spacing12, top = spacing20),
    ) {
        LiveToolChip(tool, painter, size = 36.dp, iconSize = 18.dp)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = AppTheme.typography.reading.fontSize, fontWeight = FontWeight.Bold,
                color = AppTheme.colors.onSurface)
            Text(purpose, fontSize = AppTheme.typography.caption.fontSize, color = AppTheme.colors.onSurfaceVariant)
        }
        TooltipIconButton(
            painter = painterResource(IconRes.drawable.ic_close),
            text = stringResource(Res.string.close),
            onClick = onClose,
            size = FlatIconButtonSize.Panel,
            tone = IconTone.Quiet,
        )
    }
}

/** A small uppercase heading over one part of a live tool dialog. */
@Composable
fun LiveToolSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        fontSize = AppTheme.typography.captionSmall.fontSize,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 0.11.em,
        color = AppTheme.colors.onSurfaceVariant,
        modifier = modifier,
    )
}

/**
 * A live tool dialog's foot, under a rule: the quiet secondary actions first, then -- after a
 * `Spacer(Modifier.weight(1f))` the caller places -- Close and the one filled primary.
 */
@Composable
fun LiveToolDialogFooter(content: @Composable RowScope.() -> Unit) {
    Column {
        HorizontalDivider(color = AppTheme.colors.outlineVariant)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing08),
            modifier = Modifier.fillMaxWidth().padding(
                start = spacing16, end = spacing20, top = spacing12, bottom = spacing16,
            ),
            content = content,
        )
    }
}

/** A list row in a live tool dialog: a slightly sunken panel with a hairline border. */
@Composable
fun Modifier.liveToolPanel(): Modifier {
    val shape = AppTheme.shapes.m
    return this
        .clip(shape)
        .background(AppTheme.colors.surfaceContainerLow)
        .border(1.dp, AppTheme.colors.outlineVariant, shape)
}

/** The red button that puts something on air -- Go Live, Take -- with its dot. */
@Composable
fun LiveActionButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    val ink = if (enabled) colors.onError else colors.onSurface.copy(alpha = StateAlpha.DISABLED_CONTENT)
    StandardButton(
        text = label,
        onClick = onClick,
        modifier = modifier,
        intent = ButtonIntent.Critical,
        enabled = enabled,
        leading = { Box(Modifier.size(7.dp).clip(CircleShape).background(ink)) },
    )
}

private const val ON_AIR_CHIP_ALPHA = 0.16f

/** Padding the body of a live tool dialog takes at its sides. */
val LIVE_TOOL_BODY_PADDING = spacing20
