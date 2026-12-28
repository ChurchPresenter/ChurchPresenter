package org.churchpresenter.liveoutput.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.delay
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.surface.AlertDialog
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.settings.OutputProfile
import org.churchpresenter.settings.mergingProfileOf
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.guide.GuideTargets
import org.churchpresenter.sharedui.guide.guideTarget
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.cancel
import org.churchpresenter.strings.generated.resources.confirm_delete
import org.churchpresenter.strings.generated.resources.ndi_confirm_remove_message
import org.churchpresenter.strings.generated.resources.ndi_no_receivers
import org.churchpresenter.strings.generated.resources.ndi_receivers
import org.churchpresenter.strings.generated.resources.output_profile_picker_tooltip
import org.churchpresenter.strings.generated.resources.remove
import org.churchpresenter.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** How often a card re-asks a sender how it is doing: a counter read, not a network call. */
private const val SENDER_POLL_MS = 1_000L

/**
 * What [read] says about the output at [index], asked again every second.
 *
 * Polled because it lives in the NDI or OMT library, not in Compose state: nothing invalidates the
 * composition when a receiver attaches or a renamed sender registers. Bounded by the card being open.
 */
@Composable
internal fun <T> polledFromSender(index: Int, read: (Int) -> T): State<T> =
    produceState(read(index), index) {
        while (true) {
            value = read(index)
            delay(SENDER_POLL_MS)
        }
    }

/** How many receivers watch the output at [index]: a source nobody subscribed to looks like a broken one. */
@Composable
internal fun ReceiverCountText(index: Int, receiverCount: (Int) -> Int) {
    val receivers by polledFromSender(index, receiverCount)
    Text(
        text = if (receivers > 0) {
            stringResource(Res.string.ndi_receivers, receivers)
        } else {
            stringResource(Res.string.ndi_no_receivers)
        },
        style = AppTheme.typography.caption,
        color = AppTheme.colors.onSurfaceVariant,
    )
}

/** Asks before the output named [outputLabel] is removed. */
@Composable
internal fun RemoveOutputDialog(outputLabel: String, onDismiss: () -> Unit, onRemove: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.confirm_delete)) },
        text = { Text(stringResource(Res.string.ndi_confirm_remove_message, outputLabel)) },
        confirmButton = {
            StandardButton(
                text = stringResource(Res.string.remove),
                onClick = {
                    onDismiss()
                    onRemove()
                },
                hierarchy = ButtonHierarchy.Tertiary,
            )
        },
        dismissButton = {
            StandardButton(
                text = stringResource(Res.string.cancel),
                onClick = onDismiss,
                hierarchy = ButtonHierarchy.Tertiary,
            )
        },
    )
}

/** Which network output a profile picker is for: its preview key's kind, and its guide target's. */
internal enum class NetworkOutputKind(val previewKind: String, val guideKind: String) {
    NDI(Constants.PREVIEW_OUTPUT_NDI, "ndi"),
    OMT(Constants.PREVIEW_OUTPUT_OMT, "omt"),
}

/** The labelled output-profile picker of the [kind] output at [index]. */
@Composable
internal fun OutputProfileCell(
    kind: NetworkOutputKind,
    index: Int,
    activeProfileId: String?,
    outputProfiles: List<OutputProfile>,
    labelHeight: Dp,
    onPick: (String) -> Unit,
) {
    Column(modifier = Modifier.width(OUTPUT_PROFILE_PICKER_WIDTH)) {
        Box(
            modifier = Modifier.fillMaxWidth().height(labelHeight),
            contentAlignment = Alignment.BottomStart,
        ) {
            Text(
                text = stringResource(Res.string.output_profile_picker_tooltip),
                style = AppTheme.typography.caption,
                color = AppTheme.colors.primary,
            )
        }
        OutputProfilePicker(
            profiles = outputProfiles,
            activeProfileId = activeProfileId,
            mergedBy = outputProfiles.mergingProfileOf(
                Constants.previewOutputKey(kind.previewKind, index),
                activeProfileId,
            ),
            onPick = onPick,
            modifier = Modifier.guideTarget(GuideTargets.outputProfilePicker(kind.guideKind, index)),
        )
    }
}
