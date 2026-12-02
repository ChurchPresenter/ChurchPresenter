package org.churchpresenter.schedule

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.hosanna.composables.field.Dropdown
import org.churchpresenter.hosanna.composables.field.TextField as AppTextField
import org.churchpresenter.hosanna.composables.field.NumberField
import org.churchpresenter.hosanna.composables.model.MenuEntry
import org.churchpresenter.hosanna.composables.model.NumberFieldActions
import org.churchpresenter.hosanna.composables.model.NumberRange
import org.churchpresenter.strings.generated.resources.value_dialog_decrease
import org.churchpresenter.strings.generated.resources.value_dialog_increase
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.action_field_search
import org.churchpresenter.strings.generated.resources.action_field_time
import org.churchpresenter.strings.generated.resources.action_field_prompt
import org.churchpresenter.strings.generated.resources.action_field_times
import org.churchpresenter.strings.generated.resources.action_field_song
import org.churchpresenter.strings.generated.resources.action_field_passage
import org.churchpresenter.strings.generated.resources.action_field_group
import org.churchpresenter.strings.generated.resources.action_field_layer
import org.churchpresenter.strings.generated.resources.action_field_macro
import org.churchpresenter.strings.generated.resources.action_field_macro_slot
import org.churchpresenter.strings.generated.resources.action_field_preset
import org.churchpresenter.strings.generated.resources.action_field_row
import org.churchpresenter.strings.generated.resources.action_field_scene
import org.churchpresenter.strings.generated.resources.action_field_seconds
import org.churchpresenter.strings.generated.resources.clear_layer_announcements
import org.churchpresenter.strings.generated.resources.clear_layer_captions
import org.churchpresenter.strings.generated.resources.clear_layer_graphics
import org.churchpresenter.strings.generated.resources.clear_layer_media
import org.churchpresenter.strings.generated.resources.clear_layer_messages
import org.churchpresenter.strings.generated.resources.clear_layer_props
import org.churchpresenter.strings.generated.resources.clear_layer_slide
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The fields of [action] that say what it does -- none for one that needs nothing, like Take. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RowActionFields(
    action: Action,
    choices: ActionChoices,
    rows: List<ScheduleItem>,
    onChange: (Action) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        when (action) {
            is Action.GoLive -> RowPicker(action.rowId, rows) { onChange(action.copy(rowId = it)) }
            is Action.ToPreview -> RowPicker(action.rowId, rows) { onChange(action.copy(rowId = it)) }
            is Action.Clear -> Picker(
                stringResource(Res.string.action_field_layer),
                action.layer,
                ROW_ACTION_LAYERS.map { it to layerLabel(it) },
            ) { onChange(action.copy(layer = it)) }
            is Action.ClearGroup -> NamePicker(Res.string.action_field_group, action.group, choices.clearGroups) {
                onChange(action.copy(group = it))
            }
            is Action.HoldScreen -> HoldScreenFields(action, onChange)
            is Action.Message -> MessageFields(action, choices.messages, onChange)
            is Action.Prop -> PropFields(action, choices.props, onChange)
            is Action.LowerThird -> NamePicker(Res.string.action_field_preset, action.preset, choices.lowerThirds) {
                onChange(action.copy(preset = it))
            }
            is Action.Timer -> TimerFields(action, onChange)
            is Action.OpenMedia, is Action.ShowMedia, is Action.MediaSeek, is Action.MediaVolume,
            is Action.MediaMute, is Action.MediaSubtitles, is Action.MediaScale, is Action.MediaLoop,
            -> MediaFields(action, onChange)
            is Action.SelectTab -> TabPicker(action, onChange)
            is Action.BibleOrder -> BibleOrderFields(action, choices.bibles, onChange)
            is Action.ShowSong -> TextField(stringResource(Res.string.action_field_song), action.query, WIDE) {
                onChange(action.copy(query = it))
            }
            is Action.SearchSongs -> TextField(stringResource(Res.string.action_field_search), action.query, FULL) {
                onChange(action.copy(query = it))
            }
            is Action.SongLanguageOrder -> SongLanguageOrderFields(action, choices.songLanguages, onChange)
            is Action.OpenPictures, is Action.ShowPictures, is Action.ShowPicture, is Action.PlaySlideshow,
            is Action.OpenPresentation, is Action.ShowPresentation, is Action.GoToSlide, is Action.PlayPresentation,
            is Action.PresentationLoop, is Action.PresentationBlank,
            -> SlideFields(action, onChange)
            is Action.FilterSongbook -> SongbookPicker(action, choices.songbooks, onChange)
            is Action.SearchBible -> TextField(stringResource(Res.string.action_field_search), action.query, FULL) {
                onChange(action.copy(query = it))
            }
            is Action.ShowPassage -> TextField(
                stringResource(Res.string.action_field_passage),
                action.reference,
                WIDE,
            ) { onChange(action.copy(reference = it)) }
            is Action.ObsScene -> NamePicker(Res.string.action_field_scene, action.scene, choices.obsScenes) {
                onChange(action.copy(scene = it))
            }
            is Action.AtemKey -> AtemKeyFields(action, onChange)
            is Action.AtemMacro -> CountField(stringResource(Res.string.action_field_macro_slot), action.index) {
                onChange(action.copy(index = it))
            }
            is Action.AtemCut, is Action.AtemAuto, is Action.AtemPreview, is Action.ObsStream, is Action.ObsRecord,
            is Action.HttpRequest, is Action.SendOsc, is Action.SendMidi,
            -> IntegrationFields(action, onChange)
            is Action.OpenWindow, is Action.ShowWebPage, is Action.ShowScene, is Action.Captions, is Action.FadeVolume,
            is Action.SwitchOutputProfile, is Action.SwitchOutput,
            -> OutputFields(action, choices, onChange)
            is Action.TransposeChords, is Action.AddToSchedule, is Action.LoadSchedule, is Action.ShowPictureFile,
            is Action.WaitForEvent,
            is Action.PlaySound, is Action.VmixFunction, is Action.AtemAux, is Action.AtemTransition,
            -> MoreFields(action, onChange)
            is Action.CompanionPress -> CompanionFields(action, choices.companion, onChange)
            is Action.Wait -> TextField(stringResource(Res.string.action_field_seconds), action.seconds.secondsText()) {
                it.toDoubleOrNull()?.let { seconds -> onChange(action.copy(seconds = seconds)) }
            }
            is Action.ShowAnnouncement, is Action.AnnouncementTextColor, is Action.AnnouncementBackground,
            is Action.AnnouncementPosition, is Action.AnnouncementAlignment, is Action.AnnouncementAnimation,
            is Action.AnnouncementLoops, is Action.AnnouncementShowFor, is Action.AnnouncementSpeed,
            is Action.AnnouncementFont,
            -> AnnouncementFields(action, onChange)
            is Action.RunMacroInBackground, is Action.OperatorNote, is Action.IfLive,
            is Action.GoToSection, is Action.Blackout, is Action.SelectRow,
            -> FlowFields(action, choices, rows, onChange)
            is Action.WaitUntil -> TextField(stringResource(Res.string.action_field_time), action.time, WIDE) {
                onChange(action.copy(time = it.trim()))
            }
            is Action.WaitForOperator -> TextField(
                stringResource(Res.string.action_field_prompt),
                action.prompt,
                FULL,
            ) { onChange(action.copy(prompt = it)) }
            is Action.Repeat -> TextField(
                stringResource(Res.string.action_field_times),
                action.times.toString(),
                MEDIUM,
            ) { it.filter(Char::isDigit).toIntOrNull()?.let { times -> onChange(action.copy(times = times)) } }
            is Action.RunMacro -> NamePicker(Res.string.action_field_macro, action.name, choices.macros) {
                onChange(action.copy(name = it))
            }
            else -> Unit
        }
    }
}

@Composable
private fun RowPicker(rowId: String, rows: List<ScheduleItem>, onPick: (String) -> Unit) {
    Picker(
        stringResource(Res.string.action_field_row),
        rowId,
        rows.filter { it.isContent() }.map { it.id to it.displayText },
    ) { onPick(it) }
}

/**
 * A pick from [names], or -- when there is nothing to pick from, or what is set is not among them
 * -- the name typed.
 */
@Composable
internal fun NamePicker(
    label: StringResource,
    value: String,
    names: List<String>,
    onPick: (String) -> Unit,
) {
    if (names.isEmpty() || (value.isNotBlank() && value !in names)) {
        TextField(stringResource(label), value, WIDE, onPick)
    } else {
        Picker(stringResource(label), value, names.map { it to it }, onPick = onPick)
    }
}

/** A dropdown of [options] -- value to label -- showing [value]'s label, or [value] itself when it is none of them. */
@Composable
internal fun Picker(
    label: String,
    value: String,
    options: List<Pair<String, String>>,
    width: Dp = WIDE,
    onPick: (String) -> Unit,
) {
    Dropdown(
        entries = options.map { (key, name) -> MenuEntry.Item(key, name) },
        selectedKey = value,
        onSelect = onPick,
        label = label.ifEmpty { null },
        placeholder = value,
        modifier = Modifier.width(width).testTag(rowActionFieldTag(label)),
    )
}

/** A number counted from one on screen and from zero in the action, as switchers and surfaces count. */
@Composable
internal fun CountField(label: String, zeroBased: Int, onChange: (Int) -> Unit) {
    TextField(label, (zeroBased + 1).toString()) { typed ->
        typed.filter(Char::isDigit).toIntOrNull()?.takeIf { it >= 1 }?.let { onChange(it - 1) }
    }
}

@Composable
internal fun TextField(label: String, value: String, width: Dp = NARROW, onChange: (String) -> Unit) {
    AppTextField(
        value = value,
        onValueChange = onChange,
        label = label,
        modifier = (if (width == FULL) Modifier.fillMaxWidth() else Modifier.width(width))
            .testTag(rowActionFieldTag(label)),
    )
}

/** A number within [range], stepped with its arrows or typed. */
@Composable
internal fun StepNumber(
    label: String,
    value: Double,
    range: NumberRange,
    width: Dp = MEDIUM,
    onChange: (Double) -> Unit,
) {
    NumberField(
        value = value,
        onValueChange = onChange,
        label = label,
        range = range,
        actions = NumberFieldActions(
            increase = stringResource(Res.string.value_dialog_increase),
            decrease = stringResource(Res.string.value_dialog_decrease),
        ),
        modifier = Modifier.width(width).testTag(rowActionFieldTag(label)),
    )
}

/** What [layer] -- as the live show names it -- is called where an operator clears it. */
@Composable
internal fun layerLabel(layer: String): String = stringResource(
    when (layer) {
        "MEDIA" -> Res.string.clear_layer_media
        "CAPTIONS" -> Res.string.clear_layer_captions
        "GRAPHICS" -> Res.string.clear_layer_graphics
        "PROPS" -> Res.string.clear_layer_props
        "ANNOUNCEMENTS" -> Res.string.clear_layer_announcements
        "MESSAGES" -> Res.string.clear_layer_messages
        else -> Res.string.clear_layer_slide
    },
)

internal fun rowActionFieldTag(label: String) = "row_action_field_$label"

private val NARROW = 72.dp
internal val MEDIUM = 110.dp
internal val WIDE = 220.dp

/** A field that takes its whole line. */
internal val FULL = Dp.Unspecified
internal const val TIME_CHARS = 11
