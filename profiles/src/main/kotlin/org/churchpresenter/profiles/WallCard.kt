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
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.settings.MergeKind
import org.churchpresenter.settings.OutputMerge
import org.churchpresenter.settings.TestPattern
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.wall_arrangement_cut
import org.churchpresenter.strings.generated.resources.wall_arrangement_delete
import org.churchpresenter.strings.generated.resources.wall_arrangement_live
import org.churchpresenter.strings.generated.resources.wall_arrangement_name
import org.churchpresenter.strings.generated.resources.wall_arrangement_save
import org.churchpresenter.strings.generated.resources.wall_arrangements_caption
import org.churchpresenter.strings.generated.resources.wall_auto_detect
import org.churchpresenter.strings.generated.resources.wall_caption
import org.churchpresenter.strings.generated.resources.wall_dev_note
import org.churchpresenter.strings.generated.resources.wall_free_layout
import org.churchpresenter.strings.generated.resources.wall_free_layout_sub
import org.churchpresenter.strings.generated.resources.wall_snap_overlap
import org.churchpresenter.strings.generated.resources.wall_test_bar
import org.churchpresenter.strings.generated.resources.wall_test_bars
import org.churchpresenter.strings.generated.resources.wall_test_black
import org.churchpresenter.strings.generated.resources.wall_test_card
import org.churchpresenter.strings.generated.resources.wall_test_gradient
import org.churchpresenter.strings.generated.resources.wall_test_grey
import org.churchpresenter.strings.generated.resources.wall_test_grid
import org.churchpresenter.strings.generated.resources.wall_test_numbers
import org.churchpresenter.strings.generated.resources.wall_test_off
import org.churchpresenter.strings.generated.resources.wall_test_ruler
import org.churchpresenter.strings.generated.resources.wall_test_white
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing08
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Profiles → Outputs, under the merged picture: what a video wall or projector array needs --
 * test cards, how each tile is turned, overlapped, bent and colour matched, and the layouts the
 * operator can cut between. Dev mode only; see `WallFeature`.
 */
@Composable
internal fun WallCard(
    merge: OutputMerge,
    tiles: List<WallTileInfo>,
    kind: MergeKind?,
    onDetect: () -> Unit,
    onChange: (OutputMerge) -> Unit,
) {
    SettingsGroup(caption = stringResource(Res.string.wall_caption), key = "wall") {
        SettingsWideRow {
            Text(
                stringResource(Res.string.wall_dev_note),
                fontSize = AppTheme.typography.captionSmall.fontSize,
                color = profilesPalette().faintText,
            )
        }
        SettingsSwitchRow(
            label = stringResource(Res.string.wall_free_layout),
            sub = stringResource(Res.string.wall_free_layout_sub),
            checked = merge.relaxed,
            onCheckedChange = { onChange(merge.copy(relaxed = it)) },
        )
        SettingsRow(label = stringResource(Res.string.wall_test_card)) {}
        SettingsWideRow {
            RowSegmented(
                options = TestPattern.entries.map { RowOption(it, stringResource(testPatternWord(it))) },
                selected = merge.testPattern,
                onSelect = { onChange(merge.copy(testPattern = it)) },
            )
        }
        SettingsWideRow {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing08)) {
                StandardButton(
                    text = stringResource(Res.string.wall_auto_detect),
                    onClick = onDetect,
                    hierarchy = ButtonHierarchy.Secondary,
                    intent = ButtonIntent.Neutral,
                )
                if (kind != null && kind != MergeKind.REAL_DISPLAY) {
                    StandardButton(
                        text = stringResource(Res.string.wall_snap_overlap),
                        onClick = { onChange(snappedWithOverlap(merge, tiles)) },
                        hierarchy = ButtonHierarchy.Secondary,
                        intent = ButtonIntent.Neutral,
                    )
                }
            }
        }
    }
    if (tiles.isNotEmpty()) WallTileEditor(merge, tiles, onChange)
    WallArrangements(merge, onChange)
}

/** The tiles laid left to right, each overlapping the one before by the overlap its own settings name. */
internal fun snappedWithOverlap(merge: OutputMerge, tiles: List<WallTileInfo>): OutputMerge {
    val sizes = tiles.associate { it.output to it.width }
    var x = 0
    val placed = merge.tiles.map { tile ->
        val width = sizes[tile.output] ?: return@map tile
        val overlap = tile.correction.blendX.overlapPx.coerceIn(0, width)
        val start = if (x == 0) 0 else x - overlap
        tile.copy(x = start, y = 0).also { x = start + width }
    }
    return merge.copy(tiles = placed)
}

/** The word a test card is named with. */
@Composable
internal fun testPatternWord(p: TestPattern): StringResource = when (p) {
    TestPattern.OFF -> Res.string.wall_test_off
    TestPattern.GRID -> Res.string.wall_test_grid
    TestPattern.COLOUR_BARS -> Res.string.wall_test_bars
    TestPattern.TILE_NUMBERS -> Res.string.wall_test_numbers
    TestPattern.GRADIENT -> Res.string.wall_test_gradient
    TestPattern.PIXEL_RULER -> Res.string.wall_test_ruler
    TestPattern.MOVING_BAR -> Res.string.wall_test_bar
    TestPattern.WHITE -> Res.string.wall_test_white
    TestPattern.GREY -> Res.string.wall_test_grey
    TestPattern.BLACK -> Res.string.wall_test_black
}

/** Saved layouts to cut between, and the control to save the one being edited. */
@Composable
private fun WallArrangements(merge: OutputMerge, onChange: (OutputMerge) -> Unit) {
    SettingsGroup(caption = stringResource(Res.string.wall_arrangements_caption), key = "wall-arrangements") {
        var name by remember { mutableStateOf("") }
        SettingsWideRow {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing08)) {
                TextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = stringResource(Res.string.wall_arrangement_name),
                    compact = true,
                    modifier = Modifier.weight(1f),
                )
                StandardButton(
                    text = stringResource(Res.string.wall_arrangement_save),
                    onClick = {
                        onChange(merge.savedAs(name))
                        name = ""
                    },
                    hierarchy = ButtonHierarchy.Secondary,
                    intent = ButtonIntent.Neutral,
                    enabled = name.isNotBlank(),
                )
            }
        }
        merge.arrangements.forEach { arrangement ->
            SettingsRow(
                label = arrangement.name,
                sub = stringResource(Res.string.wall_arrangement_live)
                    .takeIf { arrangement.name == merge.activeArrangement },
            ) {
                StandardButton(
                    text = stringResource(Res.string.wall_arrangement_cut),
                    onClick = { onChange(merge.cutTo(arrangement.name)) },
                    hierarchy = ButtonHierarchy.Secondary,
                    intent = ButtonIntent.Neutral,
                    enabled = arrangement.name != merge.activeArrangement,
                )
                StandardButton(
                    text = stringResource(Res.string.wall_arrangement_delete),
                    onClick = { onChange(merge.withoutArrangement(arrangement.name)) },
                    hierarchy = ButtonHierarchy.Tertiary,
                    intent = ButtonIntent.Neutral,
                )
            }
        }
    }
}
