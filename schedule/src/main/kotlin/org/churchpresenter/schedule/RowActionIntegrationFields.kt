package org.churchpresenter.schedule

import org.churchpresenter.hosanna.composables.model.NumberRange
import androidx.compose.runtime.Composable
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.action_field_body
import org.churchpresenter.strings.generated.resources.action_field_channel
import org.churchpresenter.strings.generated.resources.action_field_input
import org.churchpresenter.strings.generated.resources.action_field_me
import org.churchpresenter.strings.generated.resources.action_field_method
import org.churchpresenter.strings.generated.resources.action_field_midi_kind
import org.churchpresenter.strings.generated.resources.action_field_number
import org.churchpresenter.strings.generated.resources.action_field_osc_address
import org.churchpresenter.strings.generated.resources.action_field_osc_argument
import org.churchpresenter.strings.generated.resources.action_field_url
import org.churchpresenter.strings.generated.resources.action_field_value
import org.churchpresenter.strings.generated.resources.action_midi_cc
import org.churchpresenter.strings.generated.resources.action_midi_note
import org.jetbrains.compose.resources.stringResource

/** The fields of the ATEM, OBS, HTTP, OSC and MIDI steps. */
@Composable
internal fun IntegrationFields(action: Action, onChange: (Action) -> Unit) {
    when (action) {
        is Action.AtemCut -> MixEffectField(action.mixEffect) { onChange(action.copy(mixEffect = it)) }
        is Action.AtemAuto -> MixEffectField(action.mixEffect) { onChange(action.copy(mixEffect = it)) }
        is Action.AtemPreview -> {
            MixEffectField(action.mixEffect) { onChange(action.copy(mixEffect = it)) }
            NumberField(stringResource(Res.string.action_field_input), action.input) {
                onChange(action.copy(input = it))
            }
        }
        is Action.ObsStream -> StepSwitch(action.on) { onChange(action.copy(on = it)) }
        is Action.ObsRecord -> StepSwitch(action.on) { onChange(action.copy(on = it)) }
        is Action.HttpRequest -> HttpFields(action, onChange)
        is Action.SendOsc -> {
            TextField(stringResource(Res.string.action_field_osc_address), action.address, FULL) {
                onChange(action.copy(address = it))
            }
            TextField(stringResource(Res.string.action_field_osc_argument), action.argument, FULL) {
                onChange(action.copy(argument = it))
            }
        }
        is Action.SendMidi -> MidiFields(action, onChange)
        else -> Unit
    }
}

@Composable
private fun MixEffectField(zeroBased: Int, onChange: (Int) -> Unit) =
    CountField(stringResource(Res.string.action_field_me), zeroBased, onChange)

@Composable
private fun HttpFields(action: Action.HttpRequest, onChange: (Action) -> Unit) {
    Picker(stringResource(Res.string.action_field_method), action.method, HTTP_METHODS.map { it to it }) {
        onChange(action.copy(method = it))
    }
    TextField(stringResource(Res.string.action_field_url), action.url, FULL) { onChange(action.copy(url = it)) }
    if (action.method != "GET") {
        TextField(stringResource(Res.string.action_field_body), action.body, FULL) { onChange(action.copy(body = it)) }
    }
}

@Composable
private fun MidiFields(action: Action.SendMidi, onChange: (Action) -> Unit) {
    Picker(
        stringResource(Res.string.action_field_midi_kind),
        action.controlChange.toString(),
        listOf(
            "false" to stringResource(Res.string.action_midi_note),
            "true" to stringResource(Res.string.action_midi_cc),
        ),
    ) { onChange(action.copy(controlChange = it.toBoolean())) }
    NumberField(stringResource(Res.string.action_field_channel), action.channel, MIDI_CHANNELS) {
        onChange(action.copy(channel = it))
    }
    NumberField(stringResource(Res.string.action_field_number), action.number, 0..MIDI_DATA_MAX) {
        onChange(action.copy(number = it))
    }
    NumberField(stringResource(Res.string.action_field_value), action.value, 0..MIDI_DATA_MAX) {
        onChange(action.copy(value = it))
    }
}

/** A whole number as typed, kept to [range]. */
@Composable
private fun NumberField(label: String, value: Int, range: IntRange = 0..MAX_NUMBER, onChange: (Int) -> Unit) {
    StepNumber(label, value.toDouble(), NumberRange(range.first.toDouble(), range.last.toDouble())) {
        onChange(it.toInt())
    }
}

private val HTTP_METHODS = listOf("GET", "POST", "PUT", "DELETE")
private const val MIDI_DATA_MAX = 127
private const val MAX_NUMBER = 65_535
private val MIDI_CHANNELS = 1..16
