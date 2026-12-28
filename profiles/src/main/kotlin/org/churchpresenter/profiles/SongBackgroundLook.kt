/*
 * The right column of the Background panel — 212dp fixed, as drawn: the stage preview, what the
 * chosen background is called, the custom-colour field, the Look presets, Dim and Blur, and the
 * Apply to song book footer under a rule.
 */
package org.churchpresenter.profiles

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.songs.SONG_BACKGROUND_MAX_BLUR
import org.churchpresenter.core.models.songs.SongBackground
import org.churchpresenter.core.models.songs.SongBackgroundType
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.interaction.buttonClick
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.sharedui.composables.RecentColors
import org.churchpresenter.sharedui.utils.Utils.parseHexColor
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.background_opacity
import org.churchpresenter.strings.generated.resources.song_background_apply_to_songbook
import org.churchpresenter.strings.generated.resources.song_background_blur
import org.churchpresenter.strings.generated.resources.song_background_dim
import org.churchpresenter.strings.generated.resources.song_background_look
import org.churchpresenter.strings.generated.resources.song_background_sample_line
import org.churchpresenter.strings.generated.resources.song_background_your_color
import org.churchpresenter.strings.generated.resources.unit_px
import org.churchpresenter.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SongBackgroundLookColumn(
    background: SongBackground,
    sampleLine: String,
    stageAspect: Float,
    onChange: (SongBackground) -> Unit,
    onApplyToSongbook: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.background(AppTheme.colors.surfaceContainerLow)) {
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            SongBackgroundStage(background, sampleLine, stageAspect)
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = songBackgroundName(background),
                    style = AppTheme.typography.captionSmallBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = AppTheme.colors.onSurface,
                )
                Text(
                    text = songBackgroundMeta(background),
                    fontSize = AppTheme.typography.micro.fontSize,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = AppTheme.colors.onSurfaceVariant,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // The design shows the hex field for the Custom color tile only — a named solid
                // has nothing to type.
                if (background.type == SongBackgroundType.COLOR &&
                    background.color.lowercase() !in SONG_BACKGROUND_NAMED_COLORS
                ) {
                    YourColor(background, onChange)
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PanelCaption(stringResource(Res.string.song_background_look))
                    LookPresetGrid(background, onChange)
                }
                PanelSlider(
                    label = stringResource(Res.string.song_background_dim),
                    readout = "${background.dim}%",
                    value = background.dim,
                    max = PERCENT_MAX,
                ) { onChange(background.copy(dim = it)) }
                PanelSlider(
                    label = stringResource(Res.string.song_background_blur),
                    readout = "${background.blur}${stringResource(Res.string.unit_px)}",
                    value = background.blur,
                    max = SONG_BACKGROUND_MAX_BLUR,
                ) { onChange(background.copy(blur = it)) }
                PanelSlider(
                    label = stringResource(Res.string.background_opacity),
                    readout = "${background.opacity}%",
                    value = background.opacity,
                    max = PERCENT_MAX,
                ) { onChange(background.copy(opacity = it)) }
            }
        }
        if (onApplyToSongbook != null) {
            HorizontalDivider(color = AppTheme.colors.outlineVariant)
            Box(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(27.dp)
                        .clip(AppTheme.shapes.tile)
                        .border(1.dp, AppTheme.colors.outline, AppTheme.shapes.tile)
                        .buttonClick(onClick = onApplyToSongbook),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(Res.string.song_background_apply_to_songbook),
                        style = AppTheme.typography.captionSmallSemiBold,
                        maxLines = 1,
                        color = AppTheme.colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** The preview: the background blurred and overscanned exactly as the presenter draws it. */
@Composable
private fun SongBackgroundStage(background: SongBackground, sampleLine: String, stageAspect: Float) {
    Box(
        // The output's own shape, capped in height -- which is what the design's `aspect-ratio`
        // plus `max-height` does:
        // the tile keeps the column's width and stops growing. 92 rather than the design's 110
        // buys the column 18dp; the panel's height was raised for the third slider rather than
        // taken back from here, so the preview keeps the size the sliders were fitted around.
        modifier = Modifier.fillMaxWidth().heightIn(max = STAGE_MAX_HEIGHT)
            .aspectRatio(stageAspect, matchHeightConstraintsFirst = true)
            .clip(AppTheme.shapes.control)
            .border(1.dp, AppTheme.colors.outlineVariant, AppTheme.shapes.control),
    ) {
        SongBackgroundFill(background, Modifier.fillMaxSize())
        if (background.dim > 0) {
            Box(Modifier.fillMaxSize().background(AppTheme.colors.projector.copy(alpha = background.dim / 100f)))
        }
        Text(
            text = sampleLine.ifBlank { stringResource(Res.string.song_background_sample_line) },
            style = AppTheme.typography.overlineSemiBold,
            color = AppTheme.colors.shine,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.Center).padding(9.dp),
        )
        Text(
            text = songBackgroundBadge(background).uppercase(),
            style = AppTheme.typography.gridNumberBold,
            maxLines = 1,
            color = AppTheme.colors.shine.copy(alpha = BADGE_INK_ALPHA),
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 6.dp, bottom = 4.dp),
        )
    }
}

/** The hex field and the six one-click colours under it. */
@Composable
private fun YourColor(background: SongBackground, onChange: (SongBackground) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        PanelCaption(stringResource(Res.string.song_background_your_color))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                Modifier.size(14.dp).clip(AppTheme.shapes.tag)
                    .background(parseHexColor(background.color))
                    .border(1.dp, AppTheme.colors.outline, AppTheme.shapes.tag),
            )
            TextField(
                value = background.color,
                onValueChange = { raw ->
                    val v = raw.trim().let { if (it.startsWith("#")) it else "#$it" }.take(HEX_LENGTH)
                    onChange(background.copy(type = SongBackgroundType.COLOR, color = v))
                },
                textStyle = AppTheme.typography.code,
                modifier = Modifier.weight(1f),
                compact = true,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            backgroundSwatches(RecentColors.colors).forEach { hex ->
                val selected = background.color.equals(hex, ignoreCase = true)
                Box(
                    Modifier.weight(1f).height(16.dp).clip(AppTheme.shapes.tag)
                        .background(parseHexColor(hex))
                        .border(
                            1.dp,
                            if (selected) {
                                AppTheme.colors.primary
                            } else {
                                AppTheme.colors.outlineVariant
                            },
                            AppTheme.shapes.tag,
                        )
                        .clickable(role = Role.RadioButton) {
                            onChange(background.copy(type = SongBackgroundType.COLOR, color = hex))
                        }
                        .semantics {
                            contentDescription = hex
                            this.selected = selected
                        },
                )
            }
        }
    }
}

@Composable
private fun LookPresetGrid(background: SongBackground, onChange: (SongBackground) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SONG_BACKGROUND_LOOKS.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                pair.forEach { preset ->
                    PresetButton(
                        label = stringResource(preset.label),
                        selected = background.dim == preset.dim && background.blur == preset.blur,
                        modifier = Modifier.weight(1f),
                    ) { onChange(background.copy(dim = preset.dim, blur = preset.blur)) }
                }
            }
        }
    }
}

private val STAGE_MAX_HEIGHT = 92.dp
private const val BADGE_INK_ALPHA = 0.5f
private const val HEX_LENGTH = 7
internal const val PERCENT_MAX = 100
