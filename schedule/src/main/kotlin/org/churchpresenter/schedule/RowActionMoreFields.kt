package org.churchpresenter.schedule

import org.churchpresenter.hosanna.composables.model.NumberRange
import androidx.compose.runtime.Composable
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.action_add_file
import org.churchpresenter.strings.generated.resources.action_add_label
import org.churchpresenter.strings.generated.resources.action_add_song
import org.churchpresenter.strings.generated.resources.action_add_web
import org.churchpresenter.strings.generated.resources.action_choose_file
import org.churchpresenter.strings.generated.resources.action_choose_picture
import org.churchpresenter.strings.generated.resources.action_choose_schedule
import org.churchpresenter.strings.generated.resources.action_choose_sound
import org.churchpresenter.strings.generated.resources.action_event_clear
import org.churchpresenter.strings.generated.resources.action_event_live
import org.churchpresenter.strings.generated.resources.action_event_row
import org.churchpresenter.strings.generated.resources.action_field_add_file
import org.churchpresenter.strings.generated.resources.action_field_add_kind
import org.churchpresenter.strings.generated.resources.action_field_add_label
import org.churchpresenter.strings.generated.resources.action_field_add_song
import org.churchpresenter.strings.generated.resources.action_field_aux
import org.churchpresenter.strings.generated.resources.action_field_event
import org.churchpresenter.strings.generated.resources.action_field_input
import org.churchpresenter.strings.generated.resources.action_field_me
import org.churchpresenter.strings.generated.resources.action_field_picture_file
import org.churchpresenter.strings.generated.resources.action_field_schedule_file
import org.churchpresenter.strings.generated.resources.action_field_semitones
import org.churchpresenter.strings.generated.resources.action_field_sound_file
import org.churchpresenter.strings.generated.resources.action_field_transition_style
import org.churchpresenter.strings.generated.resources.action_field_vmix_function
import org.churchpresenter.strings.generated.resources.action_field_vmix_host
import org.churchpresenter.strings.generated.resources.action_field_vmix_input
import org.churchpresenter.strings.generated.resources.action_field_vmix_value
import org.churchpresenter.strings.generated.resources.action_field_volume
import org.churchpresenter.strings.generated.resources.action_field_web_page
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import javax.swing.filechooser.FileNameExtensionFilter

/** The fields of the schedule, picture, event, sound, vMix and ATEM routing steps. */
@Composable
internal fun MoreFields(action: Action, onChange: (Action) -> Unit) {
    when (action) {
        is Action.TransposeChords ->
            StepNumber(
                stringResource(Res.string.action_field_semitones),
                action.steps.toDouble(),
                NumberRange(-SEMITONES.toDouble(), SEMITONES.toDouble()),
                FULL,
            ) { onChange(action.copy(steps = it.toInt())) }
        is Action.AddToSchedule -> AddFields(action, onChange)
        is Action.LoadSchedule -> PathField(
            Res.string.action_field_schedule_file,
            action.file,
            SCHEDULE_FILTER,
            Res.string.action_choose_schedule,
        ) { onChange(action.copy(file = it)) }
        is Action.ShowPictureFile -> PathField(
            Res.string.action_field_picture_file,
            action.file,
            PICTURE_FILTER,
            Res.string.action_choose_picture,
        ) { onChange(action.copy(file = it)) }
        is Action.WaitForEvent -> Picker(
            stringResource(Res.string.action_field_event),
            action.event,
            EVENTS.map { (event, label) -> event to stringResource(label) },
        ) { onChange(action.copy(event = it)) }
        is Action.PlaySound -> {
            PathField(Res.string.action_field_sound_file, action.file, SOUND_FILTER, Res.string.action_choose_sound) {
                onChange(action.copy(file = it))
            }
            StepNumber(
                stringResource(Res.string.action_field_volume),
                action.volume.toDouble(),
                NumberRange(0.0, PERCENT.toDouble()),
            ) { onChange(action.copy(volume = it.toInt())) }
        }
        is Action.VmixFunction -> VmixFields(action, onChange)
        is Action.AtemAux -> {
            CountField(stringResource(Res.string.action_field_aux), action.aux) { onChange(action.copy(aux = it)) }
            StepNumber(
                stringResource(Res.string.action_field_input),
                action.input.toDouble(),
                NumberRange(0.0, MAX_INPUT),
            ) { onChange(action.copy(input = it.toInt())) }
        }
        is Action.AtemTransition -> {
            CountField(stringResource(Res.string.action_field_me), action.mixEffect) {
                onChange(action.copy(mixEffect = it))
            }
            Picker(
                stringResource(Res.string.action_field_transition_style),
                action.style,
                TRANSITION_STYLES.map { it to it.lowercase().replaceFirstChar(Char::uppercase) },
            ) { onChange(action.copy(style = it)) }
        }
        else -> Unit
    }
}

@Composable
private fun AddFields(action: Action.AddToSchedule, onChange: (Action) -> Unit) {
    Picker(
        stringResource(Res.string.action_field_add_kind),
        action.kind,
        ADD_KINDS.map { (kind, label) -> kind to stringResource(label) },
    ) { onChange(action.copy(kind = it, value = "")) }
    when (action.kind) {
        "file" -> PathField(
            Res.string.action_field_add_file,
            action.value,
            ADDABLE_FILTER,
            Res.string.action_choose_file,
        ) { onChange(action.copy(value = it)) }
        else -> TextField(stringResource(addValueLabel(action.kind)), action.value, FULL) {
            onChange(action.copy(value = it))
        }
    }
}

private fun addValueLabel(kind: String): StringResource = when (kind) {
    "web" -> Res.string.action_field_web_page
    "label" -> Res.string.action_field_add_label
    else -> Res.string.action_field_add_song
}

@Composable
private fun VmixFields(action: Action.VmixFunction, onChange: (Action) -> Unit) {
    TextField(stringResource(Res.string.action_field_vmix_host), action.host, FULL) { onChange(action.copy(host = it)) }
    TextField(stringResource(Res.string.action_field_vmix_function), action.function, FULL) {
        onChange(action.copy(function = it))
    }
    TextField(stringResource(Res.string.action_field_vmix_input), action.input, FULL) {
        onChange(action.copy(input = it))
    }
    TextField(stringResource(Res.string.action_field_vmix_value), action.value, FULL) {
        onChange(action.copy(value = it))
    }
}

/** What the steps [MoreFields] edits name, or blank for any other. */
@Composable
internal fun moreDetail(action: Action): String = when (action) {
    is Action.TransposeChords -> if (action.steps > 0) "+${action.steps}" else action.steps.toString()
    is Action.AddToSchedule -> action.value.let { if (action.kind == "file") pathName(it) else it }
    is Action.LoadSchedule -> pathName(action.file)
    is Action.ShowPictureFile -> pathName(action.file)
    is Action.WaitForEvent -> eventLabel(action.event)
    is Action.PlaySound -> pathName(action.file)
    is Action.VmixFunction -> listOf(action.function, action.input).filter { it.isNotBlank() }.joinToString(" ")
    is Action.AtemAux -> "${action.aux + 1} · ${action.input}"
    is Action.AtemTransition -> action.style.lowercase().replaceFirstChar { it.uppercase() }
    else -> ""
}

/** What a Wait for event step waits on, as the editor names it. */
@Composable
internal fun eventLabel(event: String): String =
    EVENTS.firstOrNull { it.first == event }?.second?.let { stringResource(it) } ?: event

private val ADD_KINDS = listOf(
    "song" to Res.string.action_add_song,
    "file" to Res.string.action_add_file,
    "web" to Res.string.action_add_web,
    "label" to Res.string.action_add_label,
)

private val EVENTS = listOf(
    "row" to Res.string.action_event_row,
    "live" to Res.string.action_event_live,
    "clear" to Res.string.action_event_clear,
)

private val TRANSITION_STYLES = listOf("MIX", "DIP", "WIPE", "DVE", "STING")

private val SCHEDULE_FILTER = FileNameExtensionFilter("Schedule", "cps")
private val PICTURE_FILTER = FileNameExtensionFilter("Pictures", "jpg", "jpeg", "png", "gif", "bmp", "webp")
private val SOUND_FILTER = FileNameExtensionFilter("Sounds", "wav", "aiff", "aif", "au")
private val ADDABLE_FILTER = FileNameExtensionFilter(
    "Files",
    "jpg", "jpeg", "png", "gif", "bmp", "webp", "mp4", "mov", "mkv", "avi", "webm", "mp3", "wav", "m4a", "aac",
    "flac", "ogg", "pptx", "ppt", "key", "pdf",
)
private const val SEMITONES = 11
private const val PERCENT = 100
private const val MAX_INPUT = 9_999.0
