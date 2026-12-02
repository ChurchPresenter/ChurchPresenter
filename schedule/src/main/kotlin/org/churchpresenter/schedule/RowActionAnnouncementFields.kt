package org.churchpresenter.schedule

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import org.churchpresenter.settings.utils.Constants
import androidx.compose.ui.state.ToggleableState
import org.churchpresenter.hosanna.composables.button.TextAlignmentButtons
import org.churchpresenter.hosanna.composables.button.TextStyleToggles
import org.churchpresenter.hosanna.composables.field.ColorField
import org.churchpresenter.hosanna.composables.field.PositionPicker
import org.churchpresenter.hosanna.composables.model.ColorFieldLabels
import org.churchpresenter.hosanna.composables.model.NumberRange
import org.churchpresenter.hosanna.composables.model.ScreenPosition
import org.churchpresenter.hosanna.composables.model.TextAlignment
import org.churchpresenter.hosanna.composables.model.TextStyleToggle
import org.churchpresenter.sharedui.composables.cpColorToHex
import org.churchpresenter.sharedui.composables.cpTryParseHex
import org.churchpresenter.strings.generated.resources.align_center
import org.churchpresenter.strings.generated.resources.align_left
import org.churchpresenter.strings.generated.resources.align_right
import org.churchpresenter.strings.generated.resources.canvas_opacity
import org.churchpresenter.strings.generated.resources.color_field_invalid
import org.churchpresenter.strings.generated.resources.color_field_recent
import org.churchpresenter.strings.generated.resources.dialog_choose_color
import org.churchpresenter.strings.generated.resources.none
import org.churchpresenter.strings.generated.resources.theme
import org.churchpresenter.strings.generated.resources.tooltip_bold
import org.churchpresenter.strings.generated.resources.tooltip_italic
import org.churchpresenter.strings.generated.resources.tooltip_shadow
import org.churchpresenter.strings.generated.resources.tooltip_underline
import org.churchpresenter.sharedui.composables.FontSettingsDropdown
import org.churchpresenter.sharedui.utils.rememberSystemFonts
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.action_field_animation
import org.churchpresenter.strings.generated.resources.action_field_color
import org.churchpresenter.strings.generated.resources.action_field_font
import org.churchpresenter.strings.generated.resources.action_field_font_size
import org.churchpresenter.strings.generated.resources.action_field_loops
import org.churchpresenter.strings.generated.resources.action_field_no_color
import org.churchpresenter.strings.generated.resources.action_field_position
import org.churchpresenter.strings.generated.resources.action_field_show_for
import org.churchpresenter.strings.generated.resources.action_field_speed
import org.churchpresenter.strings.generated.resources.action_field_text_announcement
import org.churchpresenter.strings.generated.resources.anim_slide_from_bottom
import org.churchpresenter.strings.generated.resources.anim_slide_from_left
import org.churchpresenter.strings.generated.resources.anim_slide_from_right
import org.churchpresenter.strings.generated.resources.anim_slide_from_top
import org.churchpresenter.strings.generated.resources.animation_fade
import org.churchpresenter.strings.generated.resources.animation_none
import org.churchpresenter.strings.generated.resources.bottom_center
import org.churchpresenter.strings.generated.resources.bottom_left
import org.churchpresenter.strings.generated.resources.bottom_right
import org.churchpresenter.strings.generated.resources.center
import org.churchpresenter.strings.generated.resources.center_left
import org.churchpresenter.strings.generated.resources.center_right
import org.churchpresenter.strings.generated.resources.left
import org.churchpresenter.strings.generated.resources.right
import org.churchpresenter.strings.generated.resources.top_center
import org.churchpresenter.strings.generated.resources.top_left
import org.churchpresenter.strings.generated.resources.top_right
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The fields of an Announcement step: its text, a color, where it sits, how it moves, or its font. */
@Composable
@Suppress("CyclomaticComplexMethod") // One branch per announcement step, by design.
internal fun AnnouncementFields(action: Action, onChange: (Action) -> Unit) {
    when (action) {
        is Action.ShowAnnouncement ->
            TextField(stringResource(Res.string.action_field_text_announcement), action.text, FULL) {
                onChange(action.copy(text = it))
            }
        is Action.AnnouncementTextColor ->
            StepColor(action.color, allowNone = false) { onChange(action.copy(color = it)) }
        is Action.AnnouncementBackground ->
            StepColor(action.color, allowNone = true) { onChange(action.copy(color = it)) }
        is Action.AnnouncementPosition -> StepPosition(action.position) { onChange(action.copy(position = it)) }
        is Action.AnnouncementAlignment -> StepAlignment(action.alignment) { onChange(action.copy(alignment = it)) }
        is Action.AnnouncementAnimation ->
            LabelledPicker(Res.string.action_field_animation, action.animation, ANIMATIONS) {
                onChange(action.copy(animation = it))
            }
        is Action.AnnouncementLoops -> StepNumber(
            stringResource(Res.string.action_field_loops),
            action.loops.toDouble(),
            NumberRange(0.0, MAX_LOOPS.toDouble()),
            FULL,
        ) { onChange(action.copy(loops = it.toInt())) }
        is Action.AnnouncementShowFor -> StepNumber(
            stringResource(Res.string.action_field_show_for),
            action.seconds.toDouble(),
            NumberRange(0.0, MAX_SHOW_SECONDS),
            FULL,
        ) { onChange(action.copy(seconds = it.toInt())) }
        is Action.AnnouncementSpeed -> StepNumber(
            stringResource(Res.string.action_field_speed),
            action.seconds,
            NumberRange(SPEED_STEP, MAX_SPEED_SECONDS, step = SPEED_STEP, decimals = 1),
        ) { onChange(action.copy(seconds = it)) }
        is Action.AnnouncementFont -> FontFields(action, onChange)
        else -> Unit
    }
}

/**
 * The font an Announcement step sets: the app's font list (`:composables` has no font picker), the
 * size, the bold, italic and underline toggles and the shadow switch. A style left off keeps what the tab has.
 */
@Composable
private fun FontFields(action: Action.AnnouncementFont, onChange: (Action) -> Unit) {
    val label = stringResource(Res.string.action_field_font)
    FontSettingsDropdown(
        label = label,
        value = action.font.orEmpty(),
        fonts = rememberSystemFonts(),
        fillWidth = true,
        modifier = Modifier.fillMaxWidth().testTag(rowActionFieldTag(label)),
    ) { onChange(action.copy(font = it.ifBlank { null })) }
    TextField(stringResource(Res.string.action_field_font_size), action.size?.toString().orEmpty(), FULL) {
        onChange(action.copy(size = it.filter(Char::isDigit).toIntOrNull()?.takeIf { size -> size > 0 }))
    }
    val names = mapOf(
        TextStyleToggle.Bold to stringResource(Res.string.tooltip_bold),
        TextStyleToggle.Italic to stringResource(Res.string.tooltip_italic),
        TextStyleToggle.Underline to stringResource(Res.string.tooltip_underline),
    )
    TextStyleToggles(
        states = mapOf(
            TextStyleToggle.Bold to toggleState(action.bold),
            TextStyleToggle.Italic to toggleState(action.italic),
            TextStyleToggle.Underline to toggleState(action.underline),
        ),
        onToggle = { style ->
            onChange(
                when (style) {
                    TextStyleToggle.Bold -> action.copy(bold = (action.bold != true).takeIf { it })
                    TextStyleToggle.Italic -> action.copy(italic = (action.italic != true).takeIf { it })
                    else -> action.copy(underline = (action.underline != true).takeIf { it })
                },
            )
        },
        contentDescription = { names[it].orEmpty() },
        shown = setOf(TextStyleToggle.Bold, TextStyleToggle.Italic, TextStyleToggle.Underline),
    )
    StepSwitch(stringResource(Res.string.tooltip_shadow), action.shadow) {
        onChange(action.copy(shadow = it.takeIf { on -> on }))
    }
}

private fun toggleState(on: Boolean?) = if (on == true) ToggleableState.On else ToggleableState.Off

@Composable
private fun LabelledPicker(
    label: StringResource,
    value: String,
    options: List<Pair<String, StringResource>>,
    onPick: (String) -> Unit,
) {
    Picker(stringResource(label), value, options.map { (key, name) -> key to stringResource(name) }, onPick = onPick)
}

/** Where the announcement sits, on the miniature screen; the step keeps the tab's position names. */
@Composable
private fun StepPosition(position: String, onPick: (String) -> Unit) {
    val names = POSITIONS.map { stringResource(it.second) }
    val index = POSITIONS.indexOfFirst { it.first == position }.coerceAtLeast(0)
    PositionPicker(
        position = ScreenPosition.entries[index],
        onPositionChange = { onPick(POSITIONS[it.ordinal].first) },
        label = stringResource(Res.string.action_field_position),
        positionName = { names[it.ordinal] },
        modifier = Modifier.testTag(rowActionFieldTag(stringResource(Res.string.action_field_position))),
    )
}

/** A step's color as hex; for a background [allowNone], clearing it leaves the background transparent. */
@Composable
private fun StepColor(color: String, allowNone: Boolean, onPick: (String) -> Unit) {
    val label = stringResource(Res.string.action_field_color)
    ColorField(
        color = if (isClear(color)) null else cpTryParseHex(color),
        onColorChange = { picked -> onPick(picked?.let { cpColorToHex(it).uppercase() } ?: TRANSPARENT) },
        label = label,
        labels = ColorFieldLabels(
            pick = stringResource(Res.string.dialog_choose_color),
            none = stringResource(Res.string.none),
            opacity = stringResource(Res.string.canvas_opacity),
            theme = stringResource(Res.string.theme),
            recent = stringResource(Res.string.color_field_recent),
            invalid = stringResource(Res.string.color_field_invalid),
        ),
        allowNone = allowNone,
        modifier = Modifier.fillMaxWidth().testTag(rowActionFieldTag(label)),
    )
}

/** Left, center or right, as the text alignment buttons: an announcement has no justify, nor any vertical alignment. */
@Composable
private fun StepAlignment(alignment: String, onPick: (String) -> Unit) {
    val names = mapOf(
        TextAlignment.Left to stringResource(Res.string.align_left),
        TextAlignment.Center to stringResource(Res.string.align_center),
        TextAlignment.Right to stringResource(Res.string.align_right),
    )
    TextAlignmentButtons(
        horizontal = ALIGNMENT_KEYS.entries.firstOrNull { it.value == alignment }?.key,
        vertical = null,
        onAlignmentChange = { picked -> ALIGNMENT_KEYS[picked]?.let(onPick) },
        contentDescription = { names[it].orEmpty() },
        shown = ALIGNMENT_KEYS.keys,
    )
}

/** What an announcement step sets, as one line. */
@Composable
internal fun announcementDetail(action: Action): String = when (action) {
    is Action.ShowAnnouncement -> action.text
    is Action.AnnouncementTextColor -> action.color
    is Action.AnnouncementBackground ->
        if (isClear(action.color)) stringResource(Res.string.action_field_no_color) else action.color
    is Action.AnnouncementPosition -> nameOf(action.position, POSITIONS)
    is Action.AnnouncementAlignment -> nameOf(action.alignment, ALIGNMENTS)
    is Action.AnnouncementAnimation -> nameOf(action.animation, ANIMATIONS)
    is Action.AnnouncementLoops -> action.loops.toString()
    is Action.AnnouncementShowFor -> "${action.seconds} s"
    is Action.AnnouncementSpeed -> "${action.seconds.secondsText()} s"
    is Action.AnnouncementFont -> listOfNotNull(action.font, action.size?.toString()).joinToString(" · ")
    else -> ""
}

@Composable
private fun nameOf(key: String, options: List<Pair<String, StringResource>>): String =
    options.firstOrNull { it.first == key }?.second?.let { stringResource(it) } ?: key

private val POSITIONS = listOf(
    Constants.TOP_LEFT to Res.string.top_left,
    Constants.TOP_CENTER to Res.string.top_center,
    Constants.TOP_RIGHT to Res.string.top_right,
    Constants.CENTER_LEFT to Res.string.center_left,
    Constants.CENTER to Res.string.center,
    Constants.CENTER_RIGHT to Res.string.center_right,
    Constants.BOTTOM_LEFT to Res.string.bottom_left,
    Constants.BOTTOM_CENTER to Res.string.bottom_center,
    Constants.BOTTOM_RIGHT to Res.string.bottom_right,
)

private val ALIGNMENTS = listOf(
    Constants.LEFT to Res.string.left,
    Constants.CENTER to Res.string.center,
    Constants.RIGHT to Res.string.right,
)

/** The animations the Announcements tab offers, in its order. */
private val ANIMATIONS = listOf(
    Constants.ANIMATION_SLIDE_FROM_BOTTOM to Res.string.anim_slide_from_bottom,
    Constants.ANIMATION_SLIDE_FROM_TOP to Res.string.anim_slide_from_top,
    Constants.ANIMATION_SLIDE_FROM_LEFT to Res.string.anim_slide_from_left,
    Constants.ANIMATION_SLIDE_FROM_RIGHT to Res.string.anim_slide_from_right,
    Constants.ANIMATION_FADE to Res.string.animation_fade,
    Constants.ANIMATION_NONE to Res.string.animation_none,
)

/** Whether [color] is a fully clear `#00xxxxxx` -- no background. */
private fun isClear(color: String): Boolean = color.length == TRANSPARENT.length && color.startsWith("#00")

private const val TRANSPARENT = "#00000000"
private val ALIGNMENT_KEYS = mapOf(
    TextAlignment.Left to Constants.LEFT,
    TextAlignment.Center to Constants.CENTER,
    TextAlignment.Right to Constants.RIGHT,
)
private const val MAX_SHOW_SECONDS = 86_400.0
private const val MAX_SPEED_SECONDS = 600.0
private const val SPEED_STEP = 0.5
private const val MAX_LOOPS = 99
