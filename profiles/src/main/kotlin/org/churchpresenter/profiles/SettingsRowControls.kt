package org.churchpresenter.profiles

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.button.SegmentedButton
import org.churchpresenter.hosanna.composables.button.TextAlignmentButtons
import org.churchpresenter.hosanna.composables.field.NumberField
import org.churchpresenter.hosanna.composables.model.NumberFieldActions
import org.churchpresenter.hosanna.composables.model.NumberRange
import org.churchpresenter.hosanna.composables.model.SegmentedButtonSize
import org.churchpresenter.hosanna.composables.model.SegmentedOption
import org.churchpresenter.hosanna.composables.model.TextAlignment
import org.churchpresenter.hosanna.composables.selection.SwitchControl
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.composables.FontSettingsDropdown
import org.churchpresenter.sharedui.composables.HexColorField
import org.churchpresenter.sharedui.guide.guideTarget
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.bottom
import org.churchpresenter.strings.generated.resources.center
import org.churchpresenter.strings.generated.resources.decrement
import org.churchpresenter.strings.generated.resources.increment
import org.churchpresenter.strings.generated.resources.left
import org.churchpresenter.strings.generated.resources.middle
import org.churchpresenter.strings.generated.resources.right
import org.churchpresenter.strings.generated.resources.top
import org.jetbrains.compose.resources.stringResource

/**
 * The controls a [SettingsRow] carries: the kit's segmented control, alignment buttons, switch, colour
 * field and number field, and the app's font picker.
 */

/**
 * One choice from a short closed list. A list wider than the room it is given continues on another
 * line rather than running off the card.
 */
@Composable
internal fun <T> RowSegmented(
    options: List<RowOption<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    /** The smaller segments, for a list that should stay on one line in a narrow strip. */
    compact: Boolean = false,
) {
    if (options.isEmpty()) return
    SegmentedButton(
        options = options.map { option ->
            var segment: Modifier = Modifier
            option.testTag?.let { segment = segment.testTag(it) }
            option.guideTarget?.let { segment = segment.guideTarget(it) }
            SegmentedOption(option.label, modifier = segment, tooltip = option.tooltip)
        },
        selectedIndex = options.indexOfFirst { it.value == selected },
        onSelectionChange = { onSelect(options[it].value) },
        modifier = modifier,
        size = if (compact) SegmentedButtonSize.Small else SegmentedButtonSize.Default,
        wrap = true,
    )
}

/** Left, center or right for the text inside its block. */
@Composable
internal fun RowHorizontalAlignment(value: String, onValueChange: (String) -> Unit) {
    val names = mapOf(
        TextAlignment.Left to stringResource(Res.string.left),
        TextAlignment.Center to stringResource(Res.string.center),
        TextAlignment.Right to stringResource(Res.string.right),
    )
    TextAlignmentButtons(
        horizontal = HORIZONTAL.entries.firstOrNull { it.value == value }?.key,
        vertical = null,
        onAlignmentChange = { picked -> HORIZONTAL[picked]?.let(onValueChange) },
        contentDescription = { names[it].orEmpty() },
        shown = HORIZONTAL.keys,
    )
}

/** Top, middle or bottom. */
@Composable
internal fun RowVerticalAlignment(value: String, onValueChange: (String) -> Unit) {
    val names = mapOf(
        TextAlignment.Top to stringResource(Res.string.top),
        TextAlignment.Middle to stringResource(Res.string.middle),
        TextAlignment.Bottom to stringResource(Res.string.bottom),
    )
    TextAlignmentButtons(
        horizontal = null,
        vertical = VERTICAL.entries.firstOrNull { it.value == value }?.key,
        onAlignmentChange = { picked -> VERTICAL[picked]?.let(onValueChange) },
        contentDescription = { names[it].orEmpty() },
        shown = VERTICAL.keys,
    )
}

private val HORIZONTAL = mapOf(
    TextAlignment.Left to Constants.LEFT,
    TextAlignment.Center to Constants.CENTER,
    TextAlignment.Right to Constants.RIGHT,
)
private val VERTICAL = mapOf(
    TextAlignment.Top to Constants.TOP,
    TextAlignment.Middle to Constants.MIDDLE,
    TextAlignment.Bottom to Constants.BOTTOM,
)

/** An on/off setting: the app's raised switch, slate when on. */
@Composable
internal fun RowSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    SwitchControl(checked = checked, onCheckedChange = onCheckedChange, modifier = modifier)
}

/** A colour: the swatch-and-hex field. */
@Composable
internal fun RowColor(color: String, onColorChange: (String) -> Unit, modifier: Modifier = Modifier) {
    HexColorField(label = "", color = color, onColorChange = onColorChange, modifier = modifier)
}

private val FIELD_HEIGHT = 34.dp
private val ROW_FONT_WIDTH = 190.dp

/** A typeface: the app's font picker, each name drawn in its own face. */
@Composable
internal fun RowFont(value: String, fonts: List<String>, onValueChange: (String) -> Unit) {
    FontSettingsDropdown(
        value = value,
        fonts = fonts,
        onValueChange = onValueChange,
        modifier = Modifier.width(ROW_FONT_WIDTH).height(FIELD_HEIGHT),
        fillWidth = true,
    )
}

/**
 * A whole number typed or stepped by [step] with its arrows, its [unit] after it.
 *
 * A typed value outside [range] is shown with an error edge and not stored; the arrows clamp.
 */
@Composable
internal fun RowStepper(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    modifier: Modifier = Modifier,
    step: Int = 1,
    unit: String? = null,
    fieldWidth: Dp = STEPPER_FIELD_WIDTH,
    testTag: String? = null,
) {
    RowNumberField(
        value,
        onValueChange,
        range,
        modifier = modifier,
        unit = unit,
        width = fieldWidth,
        step = step,
        testTag = testTag,
    )
}

private val STEPPER_FIELD_WIDTH = 66.dp

// The field's width follows its text by a count, not by asking the layout: an intrinsic-width query
// lays a Skia paragraph out on every measure, and a page of number rows paid for it each time.

/** What each character of a stepper's unit adds to its width. */
private val UNIT_CHAR_WIDTH = 6.dp

/** A stepper is its set width up to this many characters, and wider by each one past it. */
private const val STEPPER_DIGITS = 3
private val DIGIT_WIDTH = 8.dp

/** What the step arrows take beside the number. */
private val ARROWS_WIDTH = 16.dp

/**
 * The kit's number field at a row's size, with its unit and, optionally, a caption as its label --
 * the four margins are four of these side by side.
 */
@Composable
internal fun RowNumberField(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    modifier: Modifier = Modifier,
    unit: String? = null,
    caption: String? = null,
    width: Dp = STEPPER_FIELD_WIDTH,
    step: Int = 1,
    testTag: String? = null,
) {
    NumberField(
        value = value.toDouble(),
        onValueChange = { onValueChange(it.toInt()) },
        label = caption.orEmpty(),
        range = NumberRange(range.first.toDouble(), range.last.toDouble(), step = step.toDouble()),
        actions = NumberFieldActions(
            increase = stringResource(Res.string.increment),
            decrease = stringResource(Res.string.decrement),
        ),
        // At least [width], and wider by what a long number or unit needs.
        modifier = modifier.width(
            width + ARROWS_WIDTH + DIGIT_WIDTH * (value.toString().length - STEPPER_DIGITS).coerceAtLeast(0) +
                UNIT_CHAR_WIDTH * (unit?.length ?: 0),
        ),
        unit = unit,
        inputModifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
    )
}
