package org.churchpresenter.liveoutput.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.field.Menu
import org.churchpresenter.hosanna.composables.field.MenuItem
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.settings.BLANK_OUTPUT_PROFILE_ID
import org.churchpresenter.settings.OutputProfile
import org.churchpresenter.sharedui.composables.HintTooltip
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.output_profile_blank
import org.churchpresenter.strings.generated.resources.output_profile_dont_use
import org.churchpresenter.strings.generated.resources.projection_merged_by_profile
import org.jetbrains.compose.resources.stringResource

/** How wide every output profile picker on the Projection tab is: room for a profile's name. */
internal val OUTPUT_PROFILE_PICKER_WIDTH = 160.dp

/**
 * The one thing left to choose per output: which [OutputProfile] it follows.
 *
 * Everything about how an output looks and what it shows now lives on the profile, not the
 * output itself -- see `ScreenAssignment.activeProfileId`. Shared by the Screen/Browser
 * Source/NDI rows on the Projection tab and the Live Preview sidebar's swap menu, since all three
 * do exactly the same job: write `activeProfileId`.
 *
 * [onDontUse], given only for a screen row that drives a monitor, adds **Don't use** first, above Blank:
 * the monitor is marked unused and the row set to None -- see `ProjectionSettings.withScreenUnused`.
 * The network outputs have no monitor, so they never pass it.
 */
@Composable
internal fun OutputProfilePicker(
    profiles: List<OutputProfile>,
    activeProfileId: String?,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** The profile merging this output into its picture, which then decides it -- see OutputMerge.kt. */
    mergedBy: OutputProfile? = null,
    onDontUse: (() -> Unit)? = null,
) {
    if (mergedBy != null) {
        val note = stringResource(Res.string.projection_merged_by_profile, mergedBy.name.ifBlank { mergedBy.id })
        HintTooltip(note) {
            StandardButton(
                text = note,
                onClick = {},
                modifier = modifier,
                hierarchy = ButtonHierarchy.Secondary,
                intent = ButtonIntent.Neutral,
                enabled = false,
            )
        }
        return
    }
    val active = profiles.find { it.id == activeProfileId }
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        StandardButton(
            text = if (activeProfileId == BLANK_OUTPUT_PROFILE_ID) {
                stringResource(Res.string.output_profile_blank)
            } else {
                active?.let { it.name.ifBlank { it.id } }.orEmpty()
            },
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth(),
            hierarchy = ButtonHierarchy.Secondary,
            intent = ButtonIntent.Neutral,
        )
        Menu(
            expanded = expanded,
            onDismiss = { expanded = false },
        ) {
            if (onDontUse != null) {
                MenuItem(
                    label = stringResource(Res.string.output_profile_dont_use),
                    onClick = {
                        expanded = false
                        onDontUse()
                    },
                )
            }
            MenuItem(
                label = stringResource(Res.string.output_profile_blank),
                onClick = {
                    expanded = false
                    onPick(BLANK_OUTPUT_PROFILE_ID)
                },
            )
            profiles.forEach { profile ->
                MenuItem(
                    label = profile.name.ifBlank { profile.id },
                    onClick = {
                        expanded = false
                        onPick(profile.id)
                    },
                )
            }
        }
    }
}
