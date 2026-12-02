package org.churchpresenter.schedule

import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Modifier
import org.churchpresenter.sharedui.composables.LabeledSwitch
import androidx.compose.runtime.Composable
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.action_field_fade_seconds
import org.churchpresenter.strings.generated.resources.action_field_output_kind
import org.churchpresenter.strings.generated.resources.action_field_output_name
import org.churchpresenter.strings.generated.resources.action_field_profile
import org.churchpresenter.strings.generated.resources.action_field_scene_name
import org.churchpresenter.strings.generated.resources.action_field_screen
import org.churchpresenter.strings.generated.resources.action_field_switch
import org.churchpresenter.strings.generated.resources.action_field_volume_to
import org.churchpresenter.strings.generated.resources.action_field_web_page
import org.churchpresenter.strings.generated.resources.action_field_window
import org.churchpresenter.strings.generated.resources.action_window_calendar
import org.churchpresenter.strings.generated.resources.action_window_settings
import org.churchpresenter.strings.generated.resources.action_window_shortcuts
import org.churchpresenter.strings.generated.resources.action_window_song_library
import org.churchpresenter.strings.generated.resources.action_window_statistics
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The fields of the navigation, web, canvas, captions, volume fade and output steps. */
@Composable
internal fun OutputFields(action: Action, choices: ActionChoices, onChange: (Action) -> Unit) {
    when (action) {
        is Action.OpenWindow -> Picker(
            stringResource(Res.string.action_field_window),
            action.window,
            WINDOWS.map { (window, label) -> window to stringResource(label) },
        ) { onChange(action.copy(window = it)) }
        is Action.ShowWebPage -> TextField(stringResource(Res.string.action_field_web_page), action.url, FULL) {
            onChange(action.copy(url = it))
        }
        is Action.ShowScene -> NamePicker(Res.string.action_field_scene_name, action.name, choices.scenes) {
            onChange(action.copy(name = it))
        }
        is Action.Captions -> StepSwitch(action.on) { onChange(action.copy(on = it)) }
        is Action.FadeVolume -> {
            TextField(stringResource(Res.string.action_field_volume_to), action.percent.toString(), MEDIUM) { typed ->
                val percent = typed.filter(Char::isDigit).toIntOrNull()
                percent?.let { onChange(action.copy(percent = it.coerceIn(0, PERCENT))) }
            }
            TextField(stringResource(Res.string.action_field_fade_seconds), action.seconds.secondsText(), MEDIUM) {
                it.toDoubleOrNull()?.let { seconds -> onChange(action.copy(seconds = seconds.coerceAtLeast(0.0))) }
            }
        }
        is Action.SwitchOutputProfile -> {
            TextField(stringResource(Res.string.action_field_screen), action.screen, MEDIUM) {
                onChange(action.copy(screen = it))
            }
            NamePicker(Res.string.action_field_profile, action.profile, choices.profiles) {
                onChange(action.copy(profile = it))
            }
        }
        is Action.SwitchOutput -> {
            Picker(
                stringResource(Res.string.action_field_output_kind),
                action.kind,
                OUTPUT_KINDS.map { it to outputKindLabel(it) },
            ) { onChange(action.copy(kind = it)) }
            TextField(stringResource(Res.string.action_field_output_name), action.name, WIDE) {
                onChange(action.copy(name = it))
            }
            StepSwitch(action.on) { onChange(action.copy(on = it)) }
        }
        else -> Unit
    }
}

/** A step's on or off, as the app's switch: a step saved as a toggle reads as off until it is set. */
@Composable
internal fun StepSwitch(label: String, on: Boolean?, onChange: (Boolean) -> Unit) = LabeledSwitch(
    checked = on == true,
    onCheckedChange = onChange,
    label = label,
    spacing = 8.dp,
    modifier = Modifier.testTag(rowActionFieldTag(label)),
)

/** A step's on or off, under the plain On label. */
@Composable
internal fun StepSwitch(on: Boolean?, onChange: (Boolean) -> Unit) =
    StepSwitch(stringResource(Res.string.action_field_switch), on, onChange)

/** What the window [window] names is called. */
@Composable
internal fun windowLabel(window: String): String =
    WINDOWS.firstOrNull { it.first == window }?.second?.let { stringResource(it) } ?: window

/** What the output kind [kind] is called: the products' own names, which are not translated. */
internal fun outputKindLabel(kind: String): String = when (kind) {
    "ndi" -> "NDI"
    "omt" -> "OMT"
    "browser" -> "Browser Source"
    else -> kind
}

private val WINDOWS: List<Pair<String, StringResource>> = listOf(
    "SETTINGS" to Res.string.action_window_settings,
    "SONG_LIBRARY" to Res.string.action_window_song_library,
    "CALENDAR" to Res.string.action_window_calendar,
    "STATISTICS" to Res.string.action_window_statistics,
    "SHORTCUTS" to Res.string.action_window_shortcuts,
)

private val OUTPUT_KINDS = listOf("ndi", "omt", "browser")
private const val PERCENT = 100
