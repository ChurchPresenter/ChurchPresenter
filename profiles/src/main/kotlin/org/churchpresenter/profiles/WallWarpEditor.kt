package org.churchpresenter.profiles

import androidx.compose.foundation.layout.Arrangement
import org.churchpresenter.theme.spacing08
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
import org.churchpresenter.settings.CornerPin
import org.churchpresenter.settings.MESH_MAX
import org.churchpresenter.settings.TileCorrection
import org.churchpresenter.settings.UnitPoint
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.wall_mask_clear
import org.churchpresenter.strings.generated.resources.wall_mask_feather
import org.churchpresenter.strings.generated.resources.wall_mask_invert
import org.churchpresenter.strings.generated.resources.wall_mask_remove
import org.churchpresenter.strings.generated.resources.wall_mesh_size
import org.churchpresenter.strings.generated.resources.wall_point_pick
import org.churchpresenter.strings.generated.resources.wall_point_x
import org.churchpresenter.strings.generated.resources.wall_point_y
import org.churchpresenter.strings.generated.resources.wall_px
import org.churchpresenter.strings.generated.resources.wall_warp_caption
import org.churchpresenter.strings.generated.resources.wall_warp_corners
import org.churchpresenter.strings.generated.resources.wall_warp_mask
import org.churchpresenter.strings.generated.resources.wall_warp_mesh
import org.churchpresenter.strings.generated.resources.wall_warp_pad
import org.churchpresenter.strings.generated.resources.wall_warp_pad_mask
import org.churchpresenter.strings.generated.resources.wall_warp_reset
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/** Which shape of the tile the pad edits. */
private enum class WarpMode { CORNERS, MESH, MASK }

private const val UNIT = 1000f
private val POINT_RANGE = -500..1500
private const val FEATHER_MAX = 500

/** Keystone by its four corners, a mesh over the tile, or a mask cut from it -- one pad, three modes. */
@Composable
internal fun WallWarpEditor(c: TileCorrection, edit: ((TileCorrection) -> TileCorrection) -> Unit) {
    var mode by remember { mutableStateOf(WarpMode.CORNERS) }
    var picked by remember(mode) { mutableStateOf(0) }
    SettingsGroup(caption = stringResource(Res.string.wall_warp_caption), key = "wall-warp") {
        SettingsWideRow {
            RowSegmented(
                options = WarpMode.entries.map { RowOption(it, stringResource(warpModeWord(it))) },
                selected = mode,
                onSelect = { mode = it },
            )
        }
        val points = warpPoints(c, mode)
        SettingsWideRow {
            WallPad(
                points = points,
                description = stringResource(padDescription(mode)),
                onMove = { i, to ->
                    picked = i
                    edit { movePoint(it, mode, i, to) }
                },
                grid = if (mode == WarpMode.MESH) c.mesh.orFresh().columns else null,
                polygon = mode == WarpMode.MASK,
                onAdd = if (mode == WarpMode.MASK) { p -> edit { it.copy(mask = it.mask.withPoint(p)) } } else null,
            )
        }
        if (points.isNotEmpty()) {
            val index = picked.coerceIn(points.indices)
            if (points.size > 1) {
                SettingsRow(label = stringResource(Res.string.wall_point_pick)) {
                    RowStepper(index + 1, { picked = it - 1 }, 1..points.size)
                }
            }
            PointRows(points[index]) { to -> edit { movePoint(it, mode, index, to) } }
        }
        if (mode == WarpMode.MESH) MeshSize(c, edit)
        if (mode == WarpMode.MASK) MaskRows(c, edit)
        SettingsWideRow {
            StandardButton(
                text = stringResource(Res.string.wall_warp_reset),
                onClick = { edit { resetShape(it, mode) } },
                hierarchy = ButtonHierarchy.Secondary,
                intent = ButtonIntent.Neutral,
            )
        }
    }
}

@Composable
private fun PointRows(p: UnitPoint, onChange: (UnitPoint) -> Unit) {
    SettingsRow(label = stringResource(Res.string.wall_point_x)) {
        RowNumberField((p.x * UNIT).roundToInt(), { onChange(p.copy(x = it / UNIT)) }, POINT_RANGE)
    }
    SettingsRow(label = stringResource(Res.string.wall_point_y)) {
        RowNumberField((p.y * UNIT).roundToInt(), { onChange(p.copy(y = it / UNIT)) }, POINT_RANGE)
    }
}

@Composable
private fun MeshSize(c: TileCorrection, edit: ((TileCorrection) -> TileCorrection) -> Unit) {
    val mesh = c.mesh.orFresh()
    SettingsRow(label = stringResource(Res.string.wall_mesh_size)) {
        RowStepper(
            mesh.columns,
            { n -> edit { it.copy(mesh = resizedMesh(n, n)) } },
            2..MESH_MAX,
        )
    }
}

@Composable
private fun MaskRows(c: TileCorrection, edit: ((TileCorrection) -> TileCorrection) -> Unit) {
    SettingsRow(label = stringResource(Res.string.wall_mask_feather)) {
        RowStepper(
            c.mask.featherPx,
            { v -> edit { it.copy(mask = it.mask.copy(featherPx = v)) } },
            0..FEATHER_MAX,
            unit = stringResource(Res.string.wall_px),
        )
    }
    SettingsSwitchRow(
        label = stringResource(Res.string.wall_mask_invert),
        checked = c.mask.invert,
        onCheckedChange = { v -> edit { it.copy(mask = it.mask.copy(invert = v)) } },
    )
    SettingsWideRow {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing08)) {
            StandardButton(
                text = stringResource(Res.string.wall_mask_remove),
                onClick = { edit { it.copy(mask = it.mask.withoutLastPoint()) } },
                hierarchy = ButtonHierarchy.Tertiary,
                intent = ButtonIntent.Neutral,
                enabled = c.mask.points.isNotEmpty(),
            )
            StandardButton(
                text = stringResource(Res.string.wall_mask_clear),
                onClick = { edit { it.copy(mask = it.mask.copy(points = emptyList())) } },
                hierarchy = ButtonHierarchy.Tertiary,
                intent = ButtonIntent.Neutral,
                enabled = c.mask.points.isNotEmpty(),
            )
        }
    }
}

private fun padDescription(m: WarpMode) =
    if (m == WarpMode.MASK) Res.string.wall_warp_pad_mask else Res.string.wall_warp_pad

private fun warpModeWord(m: WarpMode) = when (m) {
    WarpMode.CORNERS -> Res.string.wall_warp_corners
    WarpMode.MESH -> Res.string.wall_warp_mesh
    WarpMode.MASK -> Res.string.wall_warp_mask
}

/** The handles of the shape [mode] edits. */
private fun warpPoints(c: TileCorrection, mode: WarpMode): List<UnitPoint> = when (mode) {
    WarpMode.CORNERS -> c.corners.points()
    WarpMode.MESH -> c.mesh.orFresh().nodes
    WarpMode.MASK -> c.mask.points
}

/** [c] with handle [index] of the shape [mode] edits moved to [to]. */
private fun movePoint(c: TileCorrection, mode: WarpMode, index: Int, to: UnitPoint): TileCorrection = when (mode) {
    WarpMode.CORNERS -> c.copy(corners = c.corners.withCorner(index, to))
    WarpMode.MESH -> {
        val mesh = c.mesh.orFresh()
        c.copy(mesh = mesh.withNode(index % mesh.columns, index / mesh.columns, to))
    }
    WarpMode.MASK -> c.copy(mask = c.mask.withPointAt(index, to))
}

/** [c] with the shape [mode] edits put back to nothing. */
private fun resetShape(c: TileCorrection, mode: WarpMode): TileCorrection = when (mode) {
    WarpMode.CORNERS -> c.copy(corners = CornerPin())
    WarpMode.MESH -> c.copy(mesh = null)
    WarpMode.MASK -> c.copy(mask = c.mask.copy(points = emptyList(), featherPx = 0, invert = false))
}
