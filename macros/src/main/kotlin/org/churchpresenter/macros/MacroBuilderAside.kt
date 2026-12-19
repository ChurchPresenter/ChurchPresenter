package org.churchpresenter.macros

import org.churchpresenter.hosanna.composables.field.MenuItem
import org.churchpresenter.hosanna.composables.field.Menu
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.chip.ActionChip
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ChipSize
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.icons.generated.resources.ic_arrow_down
import org.jetbrains.compose.resources.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Alignment
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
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
import org.churchpresenter.hosanna.composables.icon.Icon
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.TextUnit
import org.churchpresenter.theme.keyboardFocusRing
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.text.Text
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
import org.churchpresenter.schedule.SWITCHABLE_TABS
import org.churchpresenter.sharedui.models.labelRes
import org.churchpresenter.strings.generated.resources.macro_builder_add_tab_step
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
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing20

/** The step picked, to change, and the action library, to add one from. */
@Composable
internal fun MacroBuilderAside(model: MacroBuilderModel, rows: List<ScheduleItem>, modifier: Modifier = Modifier) {
    val choices = LocalActionChoices.current
    // Asks OBS for its scenes, as the row-action editor does when it opens.
    LaunchedEffect(Unit) { choices.onOpen() }
    Column(
        verticalArrangement = Arrangement.spacedBy(spacing12),
        modifier = modifier.background(AppTheme.colors.surfaceContainer).padding(spacing12),
    ) {
        StepEditor(model, rows)
        HorizontalDivider(color = AppTheme.colors.outlineVariant)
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
            fontSize = AppTheme.typography.caption.fontSize,
            color = AppTheme.colors.onSurfaceVariant,
        )
        return
    }
    val group = MacroActionGroup.of(action.kind)
    Column(verticalArrangement = Arrangement.spacedBy(spacing10)) {
        MacroFieldLabel(stringResource(
            Res.string.macro_builder_step_header,
            model.step + 1,
            stringResource(group.title),
        ))
        Text(
            stringResource(action.kind?.label ?: Res.string.action_unknown),
            fontSize = AppTheme.typography.subtitle.fontSize,
            fontWeight = FontWeight.Bold,
        )
        val step = model.step
        val hasFields = action.kind != null && action !is Action.ClearAll &&
            action !is Action.NextItem &&
            action !is Action.PreviousItem &&
            action !is Action.Advance &&
            action !is Action.Retreat &&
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
                fontSize = AppTheme.typography.caption.fontSize,
                color = AppTheme.colors.onSurfaceVariant,
            )
        }
        StandardButton(
            text = stringResource(Res.string.macro_builder_duplicate_step),
            onClick = { model.duplicateStep(step) },
            hierarchy = ButtonHierarchy.Secondary,
            modifier = Modifier.fillMaxWidth(),
        )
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
        verticalArrangement = Arrangement.spacedBy(spacing02),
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
                fontSize = AppTheme.typography.overline.fontSize,
                letterSpacing = 0.6.sp,
                modifier = Modifier.height(GROUP_HEADER_HEIGHT),
            )
            if (open) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing04),
                    verticalArrangement = Arrangement.spacedBy(spacing04),
                    modifier = Modifier.padding(start = spacing20, top = spacing02, bottom = spacing06),
                ) {
                    kinds.forEach { kind ->
                        val label = stringResource(kind.label)
                        Tooltip(text = stringResource(kind.hint)) {
                            if (kind == ActionKind.SELECT_TAB) {
                                TabChip(label, onAddAction)
                            } else {
                                LibraryChip(label, stringResource(Res.string.macro_builder_add_action, label)) {
                                    onAdd(kind)
                                }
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
    val shape = AppTheme.shapes.swatch
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing06),
        modifier = modifier
            .fillMaxWidth()
            .keyboardFocusRing(shape)
            .clip(shape)
            .toggleable(value = open, role = Role.Switch, onValueChange = onToggle)
            .padding(horizontal = spacing04),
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
        Text(count, fontSize = AppTheme.typography.overline.fontSize, fontWeight = FontWeight.SemiBold,
            color = AppTheme.colors.outline)
    }
}

/** The Switch tab chip: it opens the tabs, and the one picked is added as a step showing it. */
@Composable
private fun TabChip(label: String, onAdd: (Action) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        LibraryChip(label, stringResource(Res.string.macro_builder_add_tab_step), dropdown = true) { open = true }
        Menu(
            expanded = open,
            onDismiss = { open = false },
        ) {
            SWITCHABLE_TABS.forEach { tab ->
                MenuItem(
                    label = stringResource(tab.labelRes),
                    onClick = {
                        open = false
                        onAdd(Action.SelectTab(tab.name))
                    },
                )
            }
        }
    }
}

/** One action in the library: a chip that adds it as a step, or opens a [dropdown] to. */
@Composable
private fun LibraryChip(label: String, description: String, dropdown: Boolean = false, onClick: () -> Unit) =
    ActionChip(
        label = label,
        onClick = onClick,
        icon = if (dropdown) painterResource(IconRes.drawable.ic_arrow_down) else null,
        size = ChipSize.Small,
        modifier = Modifier.semantics { contentDescription = description },
    )

private val GROUP_HEADER_HEIGHT = 26.dp
private const val COLLAPSED_ROTATION = -90f
