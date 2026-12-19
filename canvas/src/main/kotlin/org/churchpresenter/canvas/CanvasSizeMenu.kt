package org.churchpresenter.canvas

import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.field.MenuDivider
import org.churchpresenter.hosanna.composables.field.MenuItem
import org.churchpresenter.hosanna.composables.field.Menu
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.hosanna.composables.button.IconButton
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.canvas_transform_h
import org.churchpresenter.strings.generated.resources.canvas_transform_w
import org.churchpresenter.hosanna.composables.field.NumberField
import org.churchpresenter.hosanna.composables.model.NumberRange
import kotlin.math.roundToInt
import org.churchpresenter.strings.generated.resources.canvas_dual_layout
import org.churchpresenter.strings.generated.resources.canvas_size
import org.churchpresenter.strings.generated.resources.canvas_size_custom
import org.churchpresenter.strings.generated.resources.canvas_size_match_output
import org.churchpresenter.strings.generated.resources.canvas_size_set
import org.churchpresenter.strings.generated.resources.canvas_size_tooltip

import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing12

/** Test handle for a scene row's canvas-size button. */
internal const val CANVAS_SIZE_BUTTON_TAG = "canvas_size_button"

/** Test handle for the menu's Landscape and portrait item. */
internal const val CANVAS_DUAL_LAYOUT_TAG = "canvas_dual_layout"

/** Test handle for the Custom row's Set button. */
internal const val CANVAS_SIZE_SET_TAG = "canvas_size_set"

/** Test handles for the Custom row's width and height fields. */
internal const val CANVAS_SIZE_WIDTH_TAG = "canvas_size_width"
internal const val CANVAS_SIZE_HEIGHT_TAG = "canvas_size_height"

private val CUSTOM_FIELD_WIDTH = 90.dp

/** `1920×1080` -- digits and a multiplication sign, the same in every language. */
private fun sizeText(width: Int, height: Int) = "$width×$height"

/**
 * A scene's canvas-size button and the menu it opens: the shapes the Profiles preview offers, one
 * entry per projection output, and a custom size.
 *
 * Choosing one hands the size to [onSetSize]; layers are fractions of the canvas, so they keep their
 * places and stretch with it. The current size is ticked wherever it appears.
 *
 * Above the sizes, Landscape and portrait turns the scene's second layout on or off through
 * [onDualLayoutChange], ticked while [dualLayout] is on. The sizes always set the main canvas; the
 * second one is the same canvas turned sideways, so it follows.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CanvasSizeMenu(
    width: Int,
    height: Int,
    outputs: List<CanvasOutputSize>,
    onSetSize: (Int, Int) -> Unit,
    dualLayout: Boolean = false,
    onDualLayoutChange: (Boolean) -> Unit = {},
) {
    var open by remember { mutableStateOf(false) }
    Box {
        Tooltip(text = stringResource(Res.string.canvas_size_tooltip, sizeText(width, height))) {
            IconButton(
                icon = Icons.Filled.AspectRatio,
                contentDescription = stringResource(Res.string.canvas_size),
                onClick = { open = true },
                modifier = Modifier.testTag(CANVAS_SIZE_BUTTON_TAG),
                size = IconButtonSize.Compact,
                hierarchy = ButtonHierarchy.Tertiary,
            )
        }
        Menu(
            expanded = open,
            onDismiss = { open = false },
        ) {
            val choose: (Int, Int) -> Unit = { w, h ->
                onSetSize(w, h)
                open = false
            }
            MenuItem(
                label = stringResource(Res.string.canvas_dual_layout),
                onClick = {
                    open = false
                    onDualLayoutChange(!dualLayout)
                },
                modifier = Modifier.testTag(CANVAS_DUAL_LAYOUT_TAG),
                selected = dualLayout,
            )
            MenuDivider()
            PreviewShapePreset.entries.forEach { preset ->
                SizeItem(preset.label, preset.width, preset.height, width, height, choose)
            }
            if (outputs.isNotEmpty()) {
                MenuDivider()
                outputs.forEach { output ->
                    SizeItem(
                        stringResource(Res.string.canvas_size_match_output, output.label),
                        output.width,
                        output.height,
                        width,
                        height,
                        choose,
                    )
                }
            }
            MenuDivider()
            CustomSizeRow(width, height, choose)
        }
    }
}

/** One size to pick, named, with its exact size beside it and a tick when it is the current one. */
@Composable
private fun SizeItem(
    label: String,
    itemWidth: Int,
    itemHeight: Int,
    currentWidth: Int,
    currentHeight: Int,
    onChoose: (Int, Int) -> Unit,
) {
    MenuItem(
        label = label,
        onClick = { onChoose(itemWidth, itemHeight) },
        selected = itemWidth == currentWidth && itemHeight == currentHeight,
        trailing = {
            Text(
                sizeText(itemWidth, itemHeight),
                style = AppTheme.typography.caption,
                color = AppTheme.colors.onSurfaceVariant,
            )
        },
    )
}

/** Any size, typed as width × height and applied with Set. */
@Composable
private fun CustomSizeRow(currentWidth: Int, currentHeight: Int, onChoose: (Int, Int) -> Unit) {
    var customWidth by remember(currentWidth) { mutableIntStateOf(currentWidth) }
    var customHeight by remember(currentHeight) { mutableIntStateOf(currentHeight) }
    Row(
        modifier = Modifier.padding(horizontal = spacing12, vertical = spacing06),
        horizontalArrangement = Arrangement.spacedBy(spacing06),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(Res.string.canvas_size_custom),
            style = AppTheme.typography.caption,
            color = AppTheme.colors.onSurface,
        )
        SideField(
            customWidth,
            stringResource(Res.string.canvas_transform_w),
            Modifier.width(CUSTOM_FIELD_WIDTH).testTag(CANVAS_SIZE_WIDTH_TAG),
        ) { customWidth = it }
        Text("×", style = AppTheme.typography.caption, color = AppTheme.colors.onSurfaceVariant)
        SideField(
            customHeight,
            stringResource(Res.string.canvas_transform_h),
            Modifier.width(CUSTOM_FIELD_WIDTH).testTag(CANVAS_SIZE_HEIGHT_TAG),
        ) { customHeight = it }
        StandardButton(
            text = stringResource(Res.string.canvas_size_set),
            onClick = { onChoose(customWidth, customHeight) },
            modifier = Modifier.testTag(CANVAS_SIZE_SET_TAG),
            hierarchy = ButtonHierarchy.Secondary,
            intent = ButtonIntent.Neutral,
        )
    }
}

/** One side of a custom canvas size, in pixels, with no label of its own: the row says what it is. */
@Composable
private fun SideField(pixels: Int, side: String, modifier: Modifier, onChange: (Int) -> Unit) {
    NumberField(
        value = pixels.toDouble(),
        onValueChange = { onChange(it.roundToInt()) },
        label = "",
        range = CANVAS_SIDE_NUMBERS,
        actions = stepActions(side),
        modifier = modifier,
    )
}

private val CANVAS_SIDE_NUMBERS = NumberRange(CANVAS_SIDE_RANGE.first.toDouble(), CANVAS_SIDE_RANGE.last.toDouble())
