package org.churchpresenter.profiles

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.settings.BlendCurve
import org.churchpresenter.settings.EdgeBlend
import org.churchpresenter.settings.OutputMerge
import org.churchpresenter.settings.TileCorrection
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.wall_bezel_sub
import org.churchpresenter.strings.generated.resources.wall_bezel_x
import org.churchpresenter.strings.generated.resources.wall_bezel_y
import org.churchpresenter.strings.generated.resources.wall_black_lift
import org.churchpresenter.strings.generated.resources.wall_blank
import org.churchpresenter.strings.generated.resources.wall_blend_gamma
import org.churchpresenter.strings.generated.resources.wall_blend_gamma_sub
import org.churchpresenter.strings.generated.resources.wall_curve
import org.churchpresenter.strings.generated.resources.wall_curve_cosine
import org.churchpresenter.strings.generated.resources.wall_curve_linear
import org.churchpresenter.strings.generated.resources.wall_curve_smooth
import org.churchpresenter.strings.generated.resources.wall_delay
import org.churchpresenter.strings.generated.resources.wall_delay_sub
import org.churchpresenter.strings.generated.resources.wall_flip_x
import org.churchpresenter.strings.generated.resources.wall_flip_y
import org.churchpresenter.strings.generated.resources.wall_ms
import org.churchpresenter.strings.generated.resources.wall_overlap_sub
import org.churchpresenter.strings.generated.resources.wall_overlap_x
import org.churchpresenter.strings.generated.resources.wall_overlap_y
import org.churchpresenter.strings.generated.resources.wall_percent
import org.churchpresenter.strings.generated.resources.wall_px
import org.churchpresenter.strings.generated.resources.wall_reset_tile
import org.churchpresenter.strings.generated.resources.wall_rotation
import org.churchpresenter.strings.generated.resources.wall_tile_caption
import org.churchpresenter.strings.generated.resources.wall_tile_pick
import org.churchpresenter.theme.spacing08
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private const val PX_RANGE = 4000
private const val DELAY_RANGE = 2000
private const val DELAY_STEP = 10
private const val GAMMA_STEP = 5
private const val LIFT_MAX = 50
private const val GAMMA_MIN = 10
private const val GAMMA_MAX = 400
private const val PERCENT = 100f
private val ROTATIONS = listOf(0, 90, 180, 270)

/** The tile picked on the page, its turn and overlap and delay, then its shape and its colour. */
@Composable
internal fun WallTileEditor(merge: OutputMerge, tiles: List<WallTileInfo>, onChange: (OutputMerge) -> Unit) {
    var picked by remember { mutableStateOf(tiles.first().output) }
    val current = tiles.firstOrNull { it.output == picked } ?: tiles.first()
    val tile = merge.tiles.firstOrNull { it.output == current.output } ?: return
    val c = tile.correction
    val edit: ((TileCorrection) -> TileCorrection) -> Unit = { f -> onChange(merge.withCorrection(current.output, f)) }
    SettingsGroup(caption = stringResource(Res.string.wall_tile_caption), key = "wall-tile") {
        SettingsRow(label = stringResource(Res.string.wall_tile_pick)) {}
        SettingsWideRow {
            RowSegmented(
                options = tiles.map { RowOption(it.output, it.label) },
                selected = current.output,
                onSelect = { picked = it },
            )
        }
        SettingsRow(label = stringResource(Res.string.wall_rotation)) {
            RowSegmented(
                options = ROTATIONS.map { RowOption(it, "$it°") },
                selected = c.rotation,
                onSelect = { v -> edit { it.copy(rotation = v) } },
            )
        }
        SettingsSwitchRow(stringResource(Res.string.wall_flip_x), c.flipX, { v -> edit { it.copy(flipX = v) } })
        SettingsSwitchRow(stringResource(Res.string.wall_flip_y), c.flipY, { v -> edit { it.copy(flipY = v) } })
        PixelRow(Res.string.wall_bezel_x, c.bezelX, Res.string.wall_bezel_sub) { v -> edit { it.copy(bezelX = v) } }
        PixelRow(Res.string.wall_bezel_y, c.bezelY, null) { v -> edit { it.copy(bezelY = v) } }
        PixelRow(Res.string.wall_overlap_x, c.blendX.overlapPx, Res.string.wall_overlap_sub) { v ->
            edit { it.copy(blendX = it.blendX.copy(overlapPx = v)) }
        }
        PixelRow(Res.string.wall_overlap_y, c.blendY.overlapPx, null) { v ->
            edit { it.copy(blendY = it.blendY.copy(overlapPx = v)) }
        }
        BlendShape(c.blendX.takeIf { it.isActive } ?: c.blendY) { f ->
            edit { it.copy(blendX = f(it.blendX), blendY = f(it.blendY)) }
        }
        SettingsRow(label = stringResource(Res.string.wall_delay), sub = stringResource(Res.string.wall_delay_sub)) {
            RowStepper(
                c.delayMs,
                { v -> edit { it.copy(delayMs = v) } },
                0..DELAY_RANGE,
                step = DELAY_STEP,
                unit = stringResource(Res.string.wall_ms),
            )
        }
        SettingsSwitchRow(stringResource(Res.string.wall_blank), c.blank, { v -> edit { it.copy(blank = v) } })
        SettingsWideRow {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing08)) {
                StandardButton(
                    text = stringResource(Res.string.wall_reset_tile),
                    onClick = { edit { TileCorrection() } },
                    hierarchy = ButtonHierarchy.Secondary,
                    intent = ButtonIntent.Neutral,
                )
            }
        }
    }
    WallWarpEditor(c, edit)
    WallColourEditor(c, merge, edit, onChange)
}

@Composable
private fun PixelRow(label: StringResource, value: Int, sub: StringResource?, onChange: (Int) -> Unit) {
    SettingsRow(label = stringResource(label), sub = sub?.let { stringResource(it) }) {
        RowStepper(value, onChange, 0..PX_RANGE, unit = stringResource(Res.string.wall_px))
    }
}

/** How the overlap fades: its curve, gamma and black level, which both overlaps of a tile share. */
@Composable
private fun BlendShape(blend: EdgeBlend, onChange: ((EdgeBlend) -> EdgeBlend) -> Unit) {
    SettingsRow(label = stringResource(Res.string.wall_curve)) {
        RowSegmented(
            options = BlendCurve.entries.map { RowOption(it, stringResource(curveWord(it))) },
            selected = blend.curve,
            onSelect = { v -> onChange { it.copy(curve = v) } },
        )
    }
    SettingsRow(
        label = stringResource(Res.string.wall_blend_gamma),
        sub = stringResource(Res.string.wall_blend_gamma_sub),
    ) {
        RowStepper(
            (blend.gamma * PERCENT).roundToInt(),
            { v -> onChange { it.copy(gamma = v / PERCENT) } },
            GAMMA_MIN..GAMMA_MAX,
            step = GAMMA_STEP,
        )
    }
    SettingsRow(label = stringResource(Res.string.wall_black_lift)) {
        RowStepper(
            (blend.blackLift * PERCENT).roundToInt(),
            { v -> onChange { it.copy(blackLift = v / PERCENT) } },
            0..LIFT_MAX,
            unit = stringResource(Res.string.wall_percent),
        )
    }
}

private fun curveWord(c: BlendCurve) = when (c) {
    BlendCurve.LINEAR -> Res.string.wall_curve_linear
    BlendCurve.SMOOTH -> Res.string.wall_curve_smooth
    BlendCurve.COSINE -> Res.string.wall_curve_cosine
}
