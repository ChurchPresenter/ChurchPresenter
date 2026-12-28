/*
 * The small controls the Background panel is assembled from — its captions, segmented toggles,
 * category pills, one swatch tile and one slider. Nothing here knows what a song background is.
 */
package org.churchpresenter.profiles

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.interaction.buttonClick
import org.churchpresenter.hosanna.composables.interaction.chipClick
import org.churchpresenter.hosanna.composables.interaction.tabClick
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.Res
import org.churchpresenter.icons.generated.resources.ic_check
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.elevationPalette
import org.churchpresenter.theme.sunken
import org.jetbrains.compose.resources.painterResource

/** The design's section caption: 9px, bold, wide-tracked, upper case. */
@Composable
internal fun PanelCaption(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = AppTheme.typography.microBold,
        color = AppTheme.colors.onSurfaceVariant,
        maxLines = 1,
        modifier = modifier,
    )
}

/** The pill-shaped group the two segmented toggles sit in. */
@Composable
internal fun SegmentedRow(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .sunken(AppTheme.shapes.control, elevationPalette())
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
internal fun Segment(label: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(24.dp)
            .alpha(if (enabled) 1f else DISABLED_SEGMENT_ALPHA)
            .clip(AppTheme.shapes.chip)
            .background(if (selected) AppTheme.colors.primary else Color.Transparent)
            .tabClick(enabled = enabled, role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = AppTheme.typography.captionSmall.fontSize,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            color = if (selected) {
                AppTheme.colors.onPrimary
            } else {
                AppTheme.colors.onSurfaceVariant
            },
        )
    }
}

/** A segment the machine cannot offer — a video background with no VLC installed, say. */
private const val DISABLED_SEGMENT_ALPHA = 0.45f

/** A category pill: outlined, tinted when it is the one showing. */
@Composable
internal fun CategoryPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(24.dp)
            .clip(AppTheme.shapes.tile)
            .background(
                if (selected) {
                    AppTheme.colors.secondaryContainer
                } else {
                    AppTheme.colors.surfaceContainerLowest
                },
            )
            .border(
                1.dp,
                if (selected) AppTheme.colors.primary else AppTheme.colors.outlineVariant,
                AppTheme.shapes.tile,
            )
            .chipClick(role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = AppTheme.typography.captionSmall.fontSize,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            color = if (selected) {
                AppTheme.colors.onSecondaryContainer
            } else {
                AppTheme.colors.onSurfaceVariant
            },
        )
    }
}

/** One of the four Look presets. */
@Composable
internal fun PresetButton(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(23.dp)
            .clip(AppTheme.shapes.chip)
            .background(
                if (selected) {
                    AppTheme.colors.secondaryContainer
                } else {
                    AppTheme.colors.surfaceContainerLowest
                },
            )
            .border(
                1.dp,
                if (selected) AppTheme.colors.primary else AppTheme.colors.outlineVariant,
                AppTheme.shapes.chip,
            )
            .buttonClick(role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = AppTheme.typography.overline.fontSize,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            color = if (selected) {
                AppTheme.colors.onSecondaryContainer
            } else {
                AppTheme.colors.onSurfaceVariant
            },
        )
    }
}

/**
 * One tile of the library grid: a preview drawn by [fill], the design's badges over it, and the
 * name beneath.
 *
 * [swatchAspect] is the output's shape, not a fixed 16:9 -- a tile is a picture of a full-screen
 * background, and the same background was drawn at two different ratios in two different pickers.
 */
@Composable
internal fun SwatchTile(
    label: String,
    selected: Boolean,
    badge: SwatchBadge,
    swatchAspect: Float,
    onClick: () -> Unit,
    fill: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(swatchAspect)
                .clip(AppTheme.shapes.control)
                .border(
                    2.dp,
                    if (selected) AppTheme.colors.primary else Color.Transparent,
                    AppTheme.shapes.control,
                )
                .clickable(role = Role.RadioButton, onClick = onClick)
                .semantics { this.selected = selected },
            contentAlignment = Alignment.Center,
        ) {
            fill()
            when (badge) {
                SwatchBadge.PLAY -> GlyphBadge(Icons.Default.PlayArrow)
                SwatchBadge.PLUS -> GlyphBadge(Icons.Default.Add)
                SwatchBadge.NONE -> Unit
            }
            if (selected) {
                Box(
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)
                        .size(15.dp).clip(CircleShape).background(AppTheme.colors.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(Res.drawable.ic_check),
                        contentDescription = null,
                        modifier = Modifier.size(9.dp),
                        tint = AppTheme.colors.onPrimary,
                    )
                }
            }
        }
        Text(
            text = label,
            fontSize = AppTheme.typography.overline.fontSize,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = if (selected) {
                AppTheme.colors.onSurface
            } else {
                AppTheme.colors.onSurfaceVariant
            },
        )
    }
}

/** Which of the design's two centre badges a tile carries, if either. */
internal enum class SwatchBadge { NONE, PLAY, PLUS }

/**
 * The badge over a tile: a real icon rather than a text glyph, which a font's line box centers by
 * its baseline and so draws visibly high in the circle.
 */
@Composable
private fun GlyphBadge(glyph: ImageVector) {
    Box(
        modifier = Modifier.size(19.dp).clip(CircleShape)
            .background(AppTheme.colors.projector.copy(alpha = BADGE_ALPHA)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = glyph,
            contentDescription = null,
            modifier = Modifier.size(12.dp),
            tint = AppTheme.colors.shine,
        )
    }
}

/**
 * The design's slider: a 4px track with a round knob, click anywhere to set. Not a Material Slider,
 * whose touch target is three times the height this panel has room for.
 */
@Composable
internal fun PanelSlider(label: String, readout: String, value: Int, max: Int, onChange: (Int) -> Unit) {
    // `pointerInput` keeps the block it was given until one of its keys changes, and `max` is a
    // constant per slider — so without this the block would hold the lambda from the composition
    // that created it, and that lambda closes over the whole background. Every drag would then
    // write back the background as it stood when the panel opened: set the dim, then the blur, and
    // the blur's write puts the old dim back. SlimSlider carries the same fix for the same reason.
    val currentOnChange by rememberUpdatedState(onChange)
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PanelCaption(label, Modifier.weight(1f))
            Text(
                text = readout,
                style = AppTheme.typography.overlineBold,
                color = AppTheme.colors.primary,
            )
        }
        Box(
            modifier = Modifier.fillMaxWidth().height(13.dp)
                .pointerInput(max) {
                    detectTapGestures { offset ->
                        currentOnChange((offset.x / size.width * max).toInt().coerceIn(0, max))
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                Modifier.fillMaxWidth().height(4.dp).clip(CircleShape)
                    .background(AppTheme.colors.surfaceContainerHighest),
            )
            val fraction = if (max == 0) 0f else value.toFloat() / max
            Box(
                Modifier.fillMaxWidth(fraction).height(4.dp).clip(CircleShape)
                    .background(AppTheme.colors.primary),
            )
            Box(
                Modifier.fillMaxWidth(fraction).fillMaxHeight(),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(AppTheme.colors.onPrimary))
            }
        }
    }
}

/** Every tile is drawn at the design's 16:9. */
private const val BADGE_ALPHA = 0.55f
