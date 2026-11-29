package org.churchpresenter.macros

import org.churchpresenter.theme.raised
import org.churchpresenter.theme.elevationPalette
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Alignment
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.schedule.ActionKind
import org.churchpresenter.schedule.LocalActionChoices
import org.churchpresenter.schedule.RowActionFields
import org.churchpresenter.schedule.kind
import org.churchpresenter.schedule.newAction
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.action_unknown
import org.churchpresenter.strings.generated.resources.macro_builder_add_action
import org.churchpresenter.strings.generated.resources.macro_builder_duplicate_step
import org.churchpresenter.strings.generated.resources.macro_builder_library
import org.churchpresenter.strings.generated.resources.macro_builder_no_fields
import org.churchpresenter.strings.generated.resources.macro_builder_pick_step
import org.churchpresenter.strings.generated.resources.macro_builder_step_header
import org.churchpresenter.theme.AppShape
import org.jetbrains.compose.resources.stringResource

/** The step picked, to change, and the action library, to add one from. */
@Composable
internal fun MacroBuilderAside(model: MacroBuilderModel, rows: List<ScheduleItem>, modifier: Modifier = Modifier) {
    val choices = LocalActionChoices.current
    // Asks OBS for its scenes, as the row-action editor does when it opens.
    LaunchedEffect(Unit) { choices.onOpen() }
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainer).padding(14.dp),
    ) {
        StepEditor(model, rows)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        MacroFieldLabel(stringResource(Res.string.macro_builder_library))
        Library(Modifier.weight(1f)) { kind -> model.addStep(newAction(kind, choices, rows)) }
    }
}

@Composable
private fun StepEditor(model: MacroBuilderModel, rows: List<ScheduleItem>) {
    val action = model.selected?.actions?.getOrNull(model.step)
    if (action == null) {
        Text(
            stringResource(Res.string.macro_builder_pick_step),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    val group = MacroActionGroup.of(action.kind)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        MacroFieldLabel(stringResource(
            Res.string.macro_builder_step_header,
            model.step + 1,
            stringResource(group.title),
        ))
        Text(
            stringResource(action.kind?.label ?: Res.string.action_unknown),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
        val step = model.step
        val hasFields = action.kind != null && action !is Action.ClearAll &&
            action !is Action.NextItem &&
            action !is Action.PreviousItem
        if (hasFields) {
            RowActionFields(action, LocalActionChoices.current, rows) { changed -> model.changeStep(step, changed) }
        } else {
            Text(
                stringResource(Res.string.macro_builder_no_fields),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SmallKey(onClick = { model.duplicateStep(step) }, height = 30.dp, modifier = Modifier.fillMaxWidth()) {
            Text(
                stringResource(Res.string.macro_builder_duplicate_step),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Library(modifier: Modifier, onAdd: (ActionKind) -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
    ) {
        MacroActionGroup.entries.forEach { group ->
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    stringResource(group.title),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp,
                    color = groupInk(group),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    group.kinds.forEach { kind ->
                        val label = stringResource(kind.label)
                        val add = stringResource(Res.string.macro_builder_add_action, label)
                        LibraryChip(label, add) { onAdd(kind) }
                    }
                }
            }
        }
    }
}

/** One action in the library: a small raised key that adds it as a step. */
@Composable
private fun LibraryChip(label: String, description: String, onClick: () -> Unit) {
    val shape = AppShape(6.dp)
    val palette = elevationPalette()
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(CHIP_HEIGHT)
            .raised(shape, palette.key, palette, pressed = pressed, hovered = hovered, lift = 1.dp)
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .padding(horizontal = 9.dp),
    ) {
        Text(label, fontSize = 11.5.sp, maxLines = 1, color = palette.key.ink)
    }
}

private val CHIP_HEIGHT = 26.dp
