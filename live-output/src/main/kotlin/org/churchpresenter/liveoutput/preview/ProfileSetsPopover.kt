package org.churchpresenter.liveoutput.preview

import org.churchpresenter.hosanna.composables.model.IconTone
import org.churchpresenter.hosanna.composables.model.FlatIconButtonSize
import org.churchpresenter.hosanna.composables.field.Menu
import org.churchpresenter.hosanna.composables.field.TextField
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.icons.generated.resources.ic_delete
import org.churchpresenter.icons.generated.resources.ic_edit
import org.churchpresenter.icons.generated.resources.ic_save
import org.churchpresenter.settings.ProfileSet
import org.churchpresenter.settings.ProjectionSettings
import org.churchpresenter.settings.isProfileSetApplied
import org.churchpresenter.settings.withProfileSetApplied
import org.churchpresenter.settings.withProfileSetRenamed
import org.churchpresenter.settings.withProfileSetSaved
import org.churchpresenter.settings.withoutProfileSet
import org.churchpresenter.sharedui.composables.TooltipIconButton
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.profile_sets
import org.churchpresenter.strings.generated.resources.profile_sets_current
import org.churchpresenter.strings.generated.resources.profile_sets_default_name
import org.churchpresenter.strings.generated.resources.profile_sets_delete
import org.churchpresenter.strings.generated.resources.profile_sets_none
import org.churchpresenter.strings.generated.resources.profile_sets_outputs
import org.churchpresenter.strings.generated.resources.profile_sets_rename
import org.churchpresenter.strings.generated.resources.profile_sets_save
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08

/** Test handles for the profile sets menu. */
internal fun profileSetTag(id: String) = "profile_set_$id"
internal fun profileSetNameTag(id: String) = "profile_set_name_$id"
internal const val TAG_SAVE_PROFILE_SET = "profile_set_save"

private val POPOVER_WIDTH = 300.dp
private val POPOVER_MAX_HEIGHT = 640.dp

/**
 * The saved profile sets, opened from their button in the preview header -- shown while the layout
 * menu's switch for it is on (`ProjectionSettings.showsProfileSetsButton`).
 */
@Composable
fun ProfileSetsPopover(
    expanded: Boolean,
    onDismiss: () -> Unit,
    proj: ProjectionSettings,
    onChange: (ProjectionSettings) -> Unit,
) {
    Menu(expanded = expanded, onDismiss = onDismiss, maxHeight = POPOVER_MAX_HEIGHT) {
        Column(modifier = Modifier.width(POPOVER_WIDTH)) {
            ProfileSetsSection(proj, onChange)
        }
    }
}

/**
 * The profile sets menu's list: the saved sets, each a record of which profile every
 * output uses, put back with a click on its row -- the one the outputs match now ticked -- and
 * renamed in place or deleted. Save current as a set adds one holding the outputs as they are, its
 * name ready to type. Hands each change back through [onChange], as the layout menu does.
 */
@Composable
private fun ProfileSetsSection(proj: ProjectionSettings, onChange: (ProjectionSettings) -> Unit) {
    SectionLabel(stringResource(Res.string.profile_sets))
    var renaming by remember { mutableStateOf<String?>(null) }
    if (proj.profileSets.isEmpty()) {
        Text(
            stringResource(Res.string.profile_sets_none),
            style = AppTheme.typography.caption,
            color = AppTheme.colors.onSurfaceVariant,
            modifier = Modifier.padding(start = spacing08, end = spacing08, bottom = spacing06),
        )
    }
    proj.profileSets.forEachIndexed { position, set ->
        SetRow(
            set = set,
            position = position,
            applied = proj.isProfileSetApplied(set),
            renaming = renaming == set.id,
            onApply = { onChange(proj.withProfileSetApplied(set.id)) },
            onRename = { renaming = set.id },
            onRenameDone = { renaming = null },
            onName = { onChange(proj.withProfileSetRenamed(set.id, it)) },
            onDelete = { onChange(proj.withoutProfileSet(set.id)) },
        )
    }
    StandardButton(
        text = stringResource(Res.string.profile_sets_save),
        onClick = {
            val saved = proj.withProfileSetSaved(name = "")
            onChange(saved)
            renaming = saved.profileSets.last().id
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(spacing06)
            .testTag(TAG_SAVE_PROFILE_SET),
        hierarchy = ButtonHierarchy.Secondary,
        intent = ButtonIntent.Neutral,
        icon = painterResource(IconRes.drawable.ic_save),
    )
}

/**
 * One saved set: a click puts it on the outputs. Ticked while the outputs match it; its name typed
 * over in place while [renaming], Enter ending it.
 */
@Composable
private fun SetRow(
    set: ProfileSet,
    position: Int,
    applied: Boolean,
    renaming: Boolean,
    onApply: () -> Unit,
    onRename: () -> Unit,
    onRenameDone: () -> Unit,
    onName: (String) -> Unit,
    onDelete: () -> Unit,
) {
    val shownName = set.name.ifBlank { stringResource(Res.string.profile_sets_default_name, position + 1) }
    val nameStyle = AppTheme.typography.body.copy(
        fontSize = AppTheme.typography.body.fontSize,
        fontWeight = FontWeight.Medium,
        color = AppTheme.colors.onSurface,
    )
    MenuRow(onClick = onApply, modifier = Modifier.testTag(profileSetTag(set.id))) {
        Box(Modifier.size(14.dp)) {
            if (applied) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = stringResource(Res.string.profile_sets_current),
                    tint = AppTheme.colors.primary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        Box(Modifier.weight(1f)) {
            if (renaming) {
                val focus = remember { FocusRequester() }
                LaunchedEffect(Unit) { focus.requestFocus() }
                TextField(
                    value = set.name,
                    onValueChange = onName,
                    modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag(profileSetNameTag(set.id)),
                    placeholder = shownName,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onRenameDone() }),
                    compact = true,
                )
            } else {
                Text(shownName, style = nameStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Text(
            stringResource(Res.string.profile_sets_outputs, set.profiles.size),
            fontSize = AppTheme.typography.captionSmall.fontSize,
            color = AppTheme.colors.onSurfaceVariant,
            maxLines = 1,
        )
        TooltipIconButton(
            painter = painterResource(IconRes.drawable.ic_edit),
            text = stringResource(Res.string.profile_sets_rename),
            onClick = onRename,
            size = FlatIconButtonSize.Compact,
            tone = IconTone.Quiet,
        )
        TooltipIconButton(
            painter = painterResource(IconRes.drawable.ic_delete),
            text = stringResource(Res.string.profile_sets_delete),
            onClick = onDelete,
            size = FlatIconButtonSize.Compact,
            tone = IconTone.Quiet,
        )
    }
}
