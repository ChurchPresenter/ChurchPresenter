package org.churchpresenter.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.composables.ColorPickerDialog
import org.churchpresenter.sharedui.utils.Utils
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.action_field_alignment
import org.churchpresenter.strings.generated.resources.action_field_animation
import org.churchpresenter.strings.generated.resources.action_field_bold
import org.churchpresenter.strings.generated.resources.action_field_color
import org.churchpresenter.strings.generated.resources.action_field_font
import org.churchpresenter.strings.generated.resources.action_field_font_size
import org.churchpresenter.strings.generated.resources.action_field_italic
import org.churchpresenter.strings.generated.resources.action_field_loops
import org.churchpresenter.strings.generated.resources.action_field_no_color
import org.churchpresenter.strings.generated.resources.action_field_position
import org.churchpresenter.strings.generated.resources.action_field_shadow
import org.churchpresenter.strings.generated.resources.action_field_show_for
import org.churchpresenter.strings.generated.resources.action_field_speed
import org.churchpresenter.strings.generated.resources.action_field_text_announcement
import org.churchpresenter.strings.generated.resources.action_field_underline
import org.churchpresenter.strings.generated.resources.action_keep_setting
import org.churchpresenter.strings.generated.resources.action_pick_color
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
import org.churchpresenter.theme.AppShape
import org.churchpresenter.theme.keyboardFocusRing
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
            ColorField(action.color, allowNone = false) { onChange(action.copy(color = it)) }
        is Action.AnnouncementBackground ->
            ColorField(action.color, allowNone = true) { onChange(action.copy(color = it)) }
        is Action.AnnouncementPosition ->
            LabelledPicker(Res.string.action_field_position, action.position, POSITIONS) {
                onChange(action.copy(position = it))
            }
        is Action.AnnouncementAlignment ->
            LabelledPicker(Res.string.action_field_alignment, action.alignment, ALIGNMENTS) {
                onChange(action.copy(alignment = it))
            }
        is Action.AnnouncementAnimation ->
            LabelledPicker(Res.string.action_field_animation, action.animation, ANIMATIONS) {
                onChange(action.copy(animation = it))
            }
        is Action.AnnouncementLoops ->
            TextField(stringResource(Res.string.action_field_loops), action.loops.toString(), MEDIUM) { typed ->
                typed.filter(Char::isDigit).toIntOrNull()
                    ?.let { onChange(action.copy(loops = it.coerceAtMost(MAX_LOOPS))) }
            }
        is Action.AnnouncementShowFor ->
            TextField(stringResource(Res.string.action_field_show_for), action.seconds.toString(), MEDIUM) {
                it.filter(Char::isDigit).toIntOrNull()?.let { seconds -> onChange(action.copy(seconds = seconds)) }
            }
        is Action.AnnouncementSpeed ->
            TextField(stringResource(Res.string.action_field_speed), action.seconds.secondsText(), MEDIUM) {
                it.toDoubleOrNull()?.takeIf { s -> s > 0 }?.let { seconds -> onChange(action.copy(seconds = seconds)) }
            }
        is Action.AnnouncementFont -> FontFields(action, onChange)
        else -> Unit
    }
}

@Composable
private fun FontFields(action: Action.AnnouncementFont, onChange: (Action) -> Unit) {
    TextField(stringResource(Res.string.action_field_font), action.font.orEmpty(), WIDE) {
        onChange(action.copy(font = it.ifBlank { null }))
    }
    TextField(stringResource(Res.string.action_field_font_size), action.size?.toString().orEmpty(), MEDIUM) {
        onChange(action.copy(size = it.filter(Char::isDigit).toIntOrNull()?.takeIf { size -> size > 0 }))
    }
    KeepPicker(Res.string.action_field_bold, action.bold) { onChange(action.copy(bold = it)) }
    KeepPicker(Res.string.action_field_italic, action.italic) { onChange(action.copy(italic = it)) }
    KeepPicker(Res.string.action_field_underline, action.underline) { onChange(action.copy(underline = it)) }
    KeepPicker(Res.string.action_field_shadow, action.shadow) { onChange(action.copy(shadow = it)) }
}

/** As set in the tab, On, or Off. */
@Composable
private fun KeepPicker(label: StringResource, on: Boolean?, onPick: (Boolean?) -> Unit) {
    Picker(
        stringResource(label),
        on.toString(),
        listOf("null" to stringResource(Res.string.action_keep_setting)) +
            listOf(true, false).map { it.toString() to switchLabel(it) },
    ) { onPick(it.toBooleanStrictOrNull()) }
}

@Composable
private fun LabelledPicker(
    label: StringResource,
    value: String,
    options: List<Pair<String, StringResource>>,
    onPick: (String) -> Unit,
) {
    Picker(stringResource(label), value, options.map { (key, name) -> key to stringResource(name) }, onPick)
}

/**
 * A color typed as `#RRGGBB`, with a swatch beside it that opens the color picker -- and, where
 * [allowNone], a None that leaves the background clear.
 */
@Composable
private fun ColorField(color: String, allowNone: Boolean, onPick: (String) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    val none = isClear(color)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextField(stringResource(Res.string.action_field_color), if (none) "" else color, MEDIUM) {
            val typed = it.trim()
            if (HEX.matches(typed)) onPick(typed.uppercase())
        }
        val shape = AppShape(6.dp)
        val pick = stringResource(Res.string.action_pick_color)
        Box(
            Modifier.size(SWATCH_SIZE)
                .keyboardFocusRing(shape)
                .clip(shape)
                .background(if (none) Color.Transparent else Utils.parseHexColor(color))
                .border(1.dp, MaterialTheme.colorScheme.outline, shape)
                .clickable(role = Role.Button) { picking = true }
                .semantics { contentDescription = pick },
        )
        if (allowNone) {
            val noneLabel = stringResource(Res.string.action_field_no_color)
            Picker("", if (none) "none" else "color", listOf("color" to pick, "none" to noneLabel)) {
                if (it == "none") onPick(TRANSPARENT) else if (none) picking = true
            }
        }
    }
    if (picking) {
        ColorPickerDialog(
            initialHex = if (none) "#000000" else color,
            onDismiss = { picking = false },
            onColorSelected = {
                onPick(it.uppercase())
                picking = false
            },
        )
    }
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
private val HEX = Regex("#([0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})")
private val SWATCH_SIZE = 28.dp
private const val MAX_LOOPS = 99
