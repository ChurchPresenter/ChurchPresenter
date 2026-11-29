package org.churchpresenter.macros

import androidx.compose.foundation.layout.height
import org.churchpresenter.strings.generated.resources.macro_builder_empty
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.churchpresenter.settings.MACRO_KEY_SLOTS
import org.churchpresenter.settings.Macro
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.macro_builder_click_to_test
import org.churchpresenter.strings.generated.resources.macro_builder_name
import org.churchpresenter.strings.generated.resources.macro_builder_option_ask
import org.churchpresenter.strings.generated.resources.macro_builder_option_deck
import org.churchpresenter.strings.generated.resources.macro_builder_option_once
import org.churchpresenter.strings.generated.resources.macro_builder_preview
import org.churchpresenter.strings.generated.resources.macro_builder_run_from
import org.churchpresenter.strings.generated.resources.macro_builder_run_from_button
import org.churchpresenter.strings.generated.resources.macro_builder_run_from_button_hint
import org.churchpresenter.strings.generated.resources.macro_builder_run_from_companion
import org.churchpresenter.strings.generated.resources.macro_builder_run_from_companion_hint
import org.churchpresenter.strings.generated.resources.macro_builder_run_from_schedule
import org.churchpresenter.strings.generated.resources.macro_builder_run_from_schedule_hint
import org.churchpresenter.strings.generated.resources.macro_builder_shortcut
import org.churchpresenter.strings.generated.resources.macro_builder_shortcuts_link
import org.churchpresenter.strings.generated.resources.macro_builder_slot
import org.churchpresenter.strings.generated.resources.macro_builder_slot_none
import org.churchpresenter.strings.generated.resources.macro_builder_slot_taken
import org.churchpresenter.strings.generated.resources.macro_builder_summary
import org.churchpresenter.strings.generated.resources.macro_builder_test
import org.churchpresenter.strings.generated.resources.macro_builder_untitled
import org.churchpresenter.strings.generated.resources.macros_deck_step
import org.churchpresenter.theme.AppShape
import org.churchpresenter.theme.components.DropdownSelector
import org.churchpresenter.theme.components.RaisedCheckbox
import org.churchpresenter.theme.components.SegmentTrack
import org.churchpresenter.theme.components.SegmentTrackItem
import org.churchpresenter.theme.components.SettingsTextField
import org.churchpresenter.theme.keyboardFocusRing
import org.jetbrains.compose.resources.stringResource
import java.net.URLEncoder
import kotlin.math.roundToInt

/** Where a macro is run from, as the builder's Run from shows it -- what each needs is a hint. */
private enum class RunFrom { BUTTON, SCHEDULE, COMPANION }
// Not built yet: Time of day, Event.

/** The macro picked: its name, key, icon, color and preview, where it runs from, its steps and options. */
@Composable
internal fun MacroBuilderForm(model: MacroBuilderModel, context: MacroBuilderContext, modifier: Modifier = Modifier) {
    val macro = model.selected
    if (macro == null) {
        // Nothing picked -- the last macro was deleted: the pane keeps its share of the window.
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier.background(MaterialTheme.colorScheme.surface).padding(40.dp),
        ) {
            Text(
                stringResource(Res.string.macro_builder_empty),
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    val index = model.drafts.indexOfFirst { it.id == macro.id }
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.background(MaterialTheme.colorScheme.surface).padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Bottom) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.weight(1f)) {
                MacroFieldLabel(stringResource(Res.string.macro_builder_name))
                SettingsTextField(
                    value = macro.name,
                    onValueChange = { name -> model.edit { it.copy(name = name) } },
                    placeholder = { Text(stringResource(Res.string.macro_builder_untitled)) },
                    fillWidth = true,
                )
            }
            ShortcutPicker(model, macro, context)
        }
        LookCard(model, macro, index, context)
        RunFromRow(macro, context.serverUrl)
        MacroBuilderSteps(model, context.rows, Modifier.weight(1f))
        Options(macro) { change -> model.edit(change) }
    }
}

/** The icon, the color and the preview key, together on one card as the design has them. */
@Composable
private fun LookCard(model: MacroBuilderModel, macro: Macro, index: Int, context: MacroBuilderContext) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(22.dp),
        modifier = Modifier.fillMaxWidth().clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        MacroIconPicker(macro.icon, macroColor(macro, index)) { icon -> model.edit { it.copy(icon = icon) } }
        ColorChooser(macro, index) { hex -> model.edit { it.copy(color = hex) } }
        Spacer(Modifier.weight(1f))
        PreviewKey(macro, index, context)
    }
}

@Composable
private fun ShortcutPicker(model: MacroBuilderModel, macro: Macro, context: MacroBuilderContext) {
    val none = stringResource(Res.string.macro_builder_slot_none)
    val options = listOf("0" to none) + (1..MACRO_KEY_SLOTS).map { slot ->
        val key = slotKeyLabel(context.shortcuts, slot)
        val owner = model.drafts.firstOrNull { it.keySlot == slot && it.id != macro.id }
        val label = if (owner != null) {
            stringResource(Res.string.macro_builder_slot_taken, slot, key, owner.name)
        } else {
            stringResource(Res.string.macro_builder_slot, slot, key)
        }
        slot.toString() to label
    }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.width(SHORTCUT_WIDTH)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MacroFieldLabel(stringResource(Res.string.macro_builder_shortcut))
            Spacer(Modifier.weight(1f))
            context.onOpenShortcuts?.let { open ->
                Text(
                    stringResource(Res.string.macro_builder_shortcuts_link) + " ↗",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.keyboardFocusRing(AppShape(4.dp)).clickable(role = Role.Button, onClick = open),
                )
            }
        }
        DropdownSelector(
            label = "",
            value = macro.keySlot.toString(),
            options = options,
            onValueChange = { model.setKeySlot(it.toIntOrNull() ?: 0) },
            compact = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun PreviewKey(macro: Macro, index: Int, context: MacroBuilderContext) {
    val running = context.running?.takeIf { it.macroId == macro.id }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp), horizontalAlignment = Alignment.End) {
            MacroFieldLabel(stringResource(Res.string.macro_builder_preview))
            Text(
                if (running != null) {
                    stringResource(Res.string.macros_deck_step, running.step + 1, running.steps)
                } else {
                    stringResource(Res.string.macro_builder_click_to_test)
                },
                fontSize = 11.sp,
                color = if (running != null) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
        val name = macro.name.ifBlank { stringResource(Res.string.macro_builder_untitled) }
        MacroKey(
            name = name,
            icon = macro.icon,
            color = macroColor(macro, index),
            keyLabel = slotKeyLabel(context.shortcuts, macro.keySlot),
            progress = running?.progress,
            onClick = { context.onRun(macro) },
            clickLabel = stringResource(Res.string.macro_builder_test, name),
            modifier = Modifier.width(PREVIEW_KEY_WIDTH),
        )
    }
}

@Composable
private fun RunFromRow(macro: Macro, serverUrl: String) {
    var from by remember { mutableStateOf(RunFrom.BUTTON) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MacroFieldLabel(stringResource(Res.string.macro_builder_run_from))
            SegmentTrack(shape = AppShape(8.dp)) {
                RunFrom.entries.forEach { option ->
                    SegmentTrackItem(
                        selected = option == from,
                        onClick = { from = option },
                        modifier = Modifier.height(SEGMENT_HEIGHT),
                    ) {
                        Text(
                            stringResource(option.label()),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 12.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            val waits = macro.actions.filterIsInstance<Action.Wait>().sumOf { it.seconds }
            Text(
                stringResource(Res.string.macro_builder_summary, macro.actions.size, waits.roundToInt()),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val hint = when (from) {
            RunFrom.BUTTON -> stringResource(Res.string.macro_builder_run_from_button_hint)
            RunFrom.SCHEDULE -> stringResource(Res.string.macro_builder_run_from_schedule_hint)
            RunFrom.COMPANION -> stringResource(
                Res.string.macro_builder_run_from_companion_hint,
                serverUrl.ifBlank { "http://<server>" },
                URLEncoder.encode(macro.name.ifBlank { macro.id }, Charsets.UTF_8).replace("+", "%20"),
            )
        }
        Text(hint, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun RunFrom.label() = when (this) {
    RunFrom.BUTTON -> Res.string.macro_builder_run_from_button
    RunFrom.SCHEDULE -> Res.string.macro_builder_run_from_schedule
    RunFrom.COMPANION -> Res.string.macro_builder_run_from_companion
}

@Composable
private fun Options(macro: Macro, onChange: ((Macro) -> Macro) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        // Not built yet: Stop if a step fails, Write each run to the service log.
        OptionBox(stringResource(Res.string.macro_builder_option_ask), macro.askBeforeRun) { on ->
            onChange { it.copy(askBeforeRun = on) }
        }
        OptionBox(stringResource(Res.string.macro_builder_option_deck), macro.showInDeck) { on ->
            onChange { it.copy(showInDeck = on) }
        }
        OptionBox(stringResource(Res.string.macro_builder_option_once), macro.runOnce) { on ->
            onChange { it.copy(runOnce = on) }
        }
    }
}

@Composable
private fun OptionBox(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .keyboardFocusRing(AppShape(6.dp))
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange),
    ) {
        RaisedCheckbox(checked = checked, onCheckedChange = null)
        Text(label, fontSize = 12.sp)
    }
}

/** A small capital label over a field. */
@Composable
internal fun MacroFieldLabel(text: String) {
    Text(
        text.uppercase(),
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private val SHORTCUT_WIDTH = 250.dp
private val PREVIEW_KEY_WIDTH = 96.dp
private val SEGMENT_HEIGHT = 28.dp
