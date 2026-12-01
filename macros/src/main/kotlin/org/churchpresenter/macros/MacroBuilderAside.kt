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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.TextUnit
import org.churchpresenter.theme.keyboardFocusRing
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
import org.churchpresenter.schedule.LocalShowControlDevMode
import org.churchpresenter.schedule.devOnly
import org.churchpresenter.schedule.RowActionFields
import org.churchpresenter.schedule.hint
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.TooltipPlacement
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Surface
import androidx.compose.ui.unit.DpOffset
import org.churchpresenter.schedule.SWITCHABLE_TABS
import org.churchpresenter.sharedui.models.labelRes
import org.churchpresenter.strings.generated.resources.macro_builder_add_tab_step
import org.churchpresenter.theme.components.AppDropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
        Library(
            Modifier.weight(1f),
            onAdd = { kind -> model.addStep(newAction(kind, choices, rows)) },
            onAddAction = model::addStep,
        )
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
            action !is Action.PreviousItem &&
            action !is Action.CycleBible &&
            action !is Action.SwapBibles &&
            action !is Action.SongSection &&
            action !is Action.SongTitle &&
            action !is Action.CycleSongLanguage &&
            action !is Action.StepPicture &&
            action !is Action.StepSlide &&
            action !is Action.PauseSlideshow &&
            action !is Action.ToggleSlideshow &&
            action !is Action.PausePresentation &&
            action !is Action.TogglePresentation &&
            action !is Action.ClearPresentation &&
            action !is Action.WaitForMediaEnd &&
            action !is Action.Media &&
            action !is Action.ResetAnnouncementTimer &&
            action !is Action.StopOtherMacros &&
            action !is Action.SongLine &&
            action !is Action.ClearText &&
            action !is Action.ReleaseScreens &&
            action !is Action.HideLowerThird &&
            action !is Action.StepTab &&
            action !is Action.StepBible &&
            action !is Action.StepSongRow &&
            action !is Action.NextQuestion &&
            action !is Action.ClearQuestion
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

/** The library's groups, each folded to its header until opened, its actions under it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Library(modifier: Modifier, onAdd: (ActionKind) -> Unit, onAddAction: (Action) -> Unit) {
    var openGroups by remember { mutableStateOf(emptySet<MacroActionGroup>()) }
    // What drives a feature still dev mode only is offered only in dev mode.
    val devMode = LocalShowControlDevMode.current
    ScrollingColumn(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        MacroActionGroup.entries.forEach { group ->
            val kinds = group.kinds.filter { devMode || !it.devOnly }
            if (kinds.isEmpty()) return@forEach
            val open = group in openGroups
            FoldHeader(
                open = open,
                onToggle = { openGroups = if (it) openGroups + group else openGroups - group },
                title = stringResource(group.title),
                count = kinds.size.toString(),
                ink = groupInk(group),
                fontSize = 10.sp,
                letterSpacing = 0.6.sp,
                modifier = Modifier.height(GROUP_HEADER_HEIGHT),
            )
            if (open) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(start = 20.dp, top = 2.dp, bottom = 6.dp),
                ) {
                    kinds.forEach { kind ->
                        HintTooltip(stringResource(kind.hint)) {
                            if (kind == ActionKind.SELECT_TAB) {
                                TabChip(stringResource(kind.label), onAddAction)
                            } else {
                                val label = stringResource(kind.label)
                                val add = stringResource(Res.string.macro_builder_add_action, label)
                                LibraryChip(label, add) { onAdd(kind) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A header that folds what is under it: a chevron, its [title] in [ink], and a [count] at the end. */
@Composable
@Suppress("LongParameterList")
private fun FoldHeader(
    open: Boolean,
    onToggle: (Boolean) -> Unit,
    title: String,
    count: String,
    ink: Color,
    fontSize: TextUnit,
    letterSpacing: TextUnit,
    modifier: Modifier = Modifier,
) {
    val shape = AppShape(5.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .fillMaxWidth()
            .keyboardFocusRing(shape)
            .clip(shape)
            .toggleable(value = open, role = Role.Switch, onValueChange = onToggle)
            .padding(horizontal = 4.dp),
    ) {
        Icon(
            Icons.Outlined.ExpandMore,
            contentDescription = null,
            tint = ink,
            modifier = Modifier.size(14.dp).rotate(if (open) 0f else COLLAPSED_ROTATION),
        )
        Text(
            title,
            fontSize = fontSize,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = letterSpacing,
            color = ink,
            modifier = Modifier.weight(1f),
        )
        Text(count, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.outline)
    }
}

/**
 * What a library chip does, in a tooltip above it once the pointer rests there -- wrapped, as the
 * longer ones run past a line.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HintTooltip(hint: String, content: @Composable () -> Unit) {
    TooltipArea(
        tooltip = {
            Surface(
                color = MaterialTheme.colorScheme.inverseSurface,
                shape = MaterialTheme.shapes.extraSmall,
                tonalElevation = 4.dp,
            ) {
                Text(
                    hint,
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.widthIn(max = HINT_MAX_WIDTH).padding(horizontal = 8.dp, vertical = 5.dp),
                )
            }
        },
        delayMillis = HINT_DELAY_MS,
        tooltipPlacement = TooltipPlacement.ComponentRect(
            anchor = Alignment.TopCenter,
            alignment = Alignment.TopCenter,
            offset = DpOffset(0.dp, -HINT_GAP),
        ),
        content = content,
    )
}

/** The Switch tab chip: it opens the tabs, and the one picked is added as a step showing it. */
@Composable
private fun TabChip(label: String, onAdd: (Action) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        LibraryChip(label, stringResource(Res.string.macro_builder_add_tab_step), dropdown = true) { open = true }
        AppDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            SWITCHABLE_TABS.forEach { tab ->
                DropdownMenuItem(
                    text = { Text(stringResource(tab.labelRes), fontSize = 12.sp) },
                    onClick = {
                        open = false
                        onAdd(Action.SelectTab(tab.name))
                    },
                )
            }
        }
    }
}

/** One action in the library: a small raised key that adds it as a step, or opens a [dropdown] to. */
@Composable
private fun LibraryChip(label: String, description: String, dropdown: Boolean = false, onClick: () -> Unit) {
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
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, fontSize = 11.5.sp, maxLines = 1, color = palette.key.ink)
            if (dropdown) {
                Icon(
                    Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = palette.key.ink,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

private val CHIP_HEIGHT = 26.dp
private val HINT_MAX_WIDTH = 260.dp
private val HINT_GAP = 6.dp
private const val HINT_DELAY_MS = 400
private val GROUP_HEADER_HEIGHT = 26.dp
private const val COLLAPSED_ROTATION = -90f
