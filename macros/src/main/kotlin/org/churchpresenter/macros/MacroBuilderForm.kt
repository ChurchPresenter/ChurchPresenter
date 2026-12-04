package org.churchpresenter.macros

import org.churchpresenter.hosanna.composables.button.SegmentedButton
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.SegmentedButtonSize
import org.churchpresenter.hosanna.composables.model.SegmentedOption
import org.churchpresenter.hosanna.composables.selection.Checkbox
import org.churchpresenter.strings.generated.resources.macro_builder_empty
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.churchpresenter.settings.Macro
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.macro_builder_copy_link
import org.churchpresenter.strings.generated.resources.macro_builder_link_copied
import org.churchpresenter.strings.generated.resources.macro_builder_name
import org.churchpresenter.strings.generated.resources.macro_builder_option_ask
import org.churchpresenter.strings.generated.resources.macro_builder_option_deck
import org.churchpresenter.strings.generated.resources.macro_builder_option_once
import org.churchpresenter.strings.generated.resources.macro_builder_run_from
import org.churchpresenter.strings.generated.resources.macro_builder_run_from_button
import org.churchpresenter.strings.generated.resources.macro_builder_run_from_button_hint
import org.churchpresenter.strings.generated.resources.macro_builder_run_from_companion
import org.churchpresenter.strings.generated.resources.macro_builder_run_from_companion_hint
import org.churchpresenter.strings.generated.resources.macro_builder_run_from_schedule
import org.churchpresenter.strings.generated.resources.macro_builder_run_from_schedule_hint
import org.churchpresenter.strings.generated.resources.macro_builder_summary
import org.churchpresenter.strings.generated.resources.macro_builder_test
import org.churchpresenter.strings.generated.resources.macro_builder_untitled
import org.churchpresenter.sharedui.utils.SystemClipboard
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
        LookCard(model, macro, index, context)
        RunFromRow(macro, context.serverUrl)
        MacroBuilderSteps(model, context.rows, Modifier.weight(1f))
        Options(macro) { change -> model.edit(change) }
    }
}

/** The name, the icon, the color and the key, together on one card as the design has them. */
@Composable
private fun LookCard(model: MacroBuilderModel, macro: Macro, index: Int, context: MacroBuilderContext) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth().clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        TextField(
            value = macro.name,
            onValueChange = { name -> model.edit { it.copy(name = name) } },
            label = stringResource(Res.string.macro_builder_name),
            placeholder = stringResource(Res.string.macro_builder_untitled),
            modifier = Modifier.fillMaxWidth(NAME_WIDTH_FRACTION),
        )
        MacroIconPicker(macro.icon, macroColor(macro, index)) { icon -> model.edit { it.copy(icon = icon) } }
        ColorChooser(
            macro,
            index,
            onPickColor = { hex -> model.edit { it.copy(color = hex) } },
            onPickBackground = { hex -> model.edit { it.copy(background = hex) } },
        )
        Spacer(Modifier.weight(1f))
        PreviewKey(macro, index, context)
    }
}

/** The macro's key as the Macros strip shows it: pressed, it runs the macro to test it. */
@Composable
private fun PreviewKey(macro: Macro, index: Int, context: MacroBuilderContext) {
    val running = context.running?.takeIf { it.macroId == macro.id }
    val name = macro.name.ifBlank { stringResource(Res.string.macro_builder_untitled) }
    MacroStripKey(
        name = name,
        icon = macro.icon,
        color = macroColor(macro, index),
        background = macroBackground(macro),
        keyLabel = slotKeyLabel(context.shortcuts, macro.keySlot),
        progress = running?.progress,
        onClick = { context.onRun(macro) },
        clickLabel = stringResource(Res.string.macro_builder_test, name),
    )
}

@Composable
private fun RunFromRow(macro: Macro, serverUrl: String) {
    var from by remember { mutableStateOf(RunFrom.BUTTON) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MacroFieldLabel(stringResource(Res.string.macro_builder_run_from))
            val options = RunFrom.entries.map { SegmentedOption(stringResource(it.label())) }
            SegmentedButton(
                options = options,
                selectedIndex = from.ordinal,
                onSelectionChange = { from = RunFrom.entries[it] },
                size = SegmentedButtonSize.Small,
            )
            Spacer(Modifier.weight(1f))
            val waits = macro.actions.filterIsInstance<Action.Wait>().sumOf { it.seconds }
            Text(
                stringResource(Res.string.macro_builder_summary, macro.actions.size, waits.roundToInt()),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val encodedName = URLEncoder.encode(macro.name.ifBlank { macro.id }, Charsets.UTF_8).replace("+", "%20")
        val hint = when (from) {
            RunFrom.BUTTON -> stringResource(Res.string.macro_builder_run_from_button_hint)
            RunFrom.SCHEDULE -> stringResource(Res.string.macro_builder_run_from_schedule_hint)
            RunFrom.COMPANION -> stringResource(
                Res.string.macro_builder_run_from_companion_hint,
                serverUrl.ifBlank { "http://<server>" },
                encodedName,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                hint,
                fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            if (from == RunFrom.COMPANION && serverUrl.isNotBlank()) {
                CopyLinkButton("$serverUrl${Constants.ENDPOINT_MACRO}/$encodedName")
            }
        }
    }
}

/** Puts [link] on the clipboard, and says so until the link changes. */
@Composable
private fun CopyLinkButton(link: String) {
    var copied by remember(link) { mutableStateOf(false) }
    StandardButton(
        text = stringResource(if (copied) Res.string.macro_builder_link_copied else Res.string.macro_builder_copy_link),
        onClick = { copied = SystemClipboard.copy(link) },
        hierarchy = ButtonHierarchy.Tertiary,
    )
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
private fun OptionBox(label: String, checked: Boolean, onChange: (Boolean) -> Unit) =
    Checkbox(checked = checked, onCheckedChange = onChange, label = label, compact = true)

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

/** The name field's share of the card's width. */
private const val NAME_WIDTH_FRACTION = 1f / 3
