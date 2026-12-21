package org.churchpresenter.appsettings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tv
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.background
import org.churchpresenter.strings.generated.resources.content_outputs
import org.churchpresenter.strings.generated.resources.content_outputs_enabled_short
import org.churchpresenter.strings.generated.resources.detected_screens
import org.churchpresenter.strings.generated.resources.display_mode
import org.churchpresenter.strings.generated.resources.full_screen
import org.churchpresenter.strings.generated.resources.identify_screen
import org.churchpresenter.strings.generated.resources.key_output
import org.churchpresenter.strings.generated.resources.key_output_none
import org.churchpresenter.strings.generated.resources.presenter_windows_count
import org.churchpresenter.strings.generated.resources.projection
import org.churchpresenter.strings.generated.resources.projection_auto_display
import org.churchpresenter.strings.generated.resources.projection_target_display
import org.churchpresenter.strings.generated.resources.screen_assignment
import org.churchpresenter.strings.generated.resources.setup_proj_assign_note
import org.churchpresenter.strings.generated.resources.setup_proj_lang_note
import org.churchpresenter.strings.generated.resources.setup_proj_rows_note
import org.churchpresenter.strings.generated.resources.setup_proj_step1
import org.churchpresenter.strings.generated.resources.setup_proj_step2
import org.churchpresenter.strings.generated.resources.setup_proj_step5
import org.churchpresenter.strings.generated.resources.setup_proj_subtitle
import org.churchpresenter.strings.generated.resources.setup_proj_tip
import org.churchpresenter.strings.generated.resources.setup_proj_tip2
import org.churchpresenter.strings.generated.resources.setup_proj_title
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.jetbrains.compose.resources.stringResource

// ── Step 6: projection ───────────────────────────────────────────────────────────────────────

@Composable
internal fun ProjectionStep(onOpenSettings: () -> Unit) {
    WizardPanelHeader(
        icon = Icons.Filled.Tv,
        title = stringResource(Res.string.setup_proj_title),
        subtitle = stringResource(Res.string.setup_proj_subtitle),
        instructionCount = PROJECTION_INSTRUCTIONS,
    )
    InstructionStep(number = 1, text = stringResource(Res.string.setup_proj_step1))
    InstructionStep(number = 2, text = stringResource(Res.string.setup_proj_step2)) {
        OpenSettingsButton(onOpenSettings)
        SettingsTabHint(highlightedTab = stringResource(Res.string.projection))
    }
    // Replaces "set the number of projection windows": there is no such control, and never was one
    // the user could reach — "Presenter windows" is a read-only line that follows the assignments.
    InstructionStep(number = 3, text = stringResource(Res.string.setup_proj_rows_note))
    InstructionStep(number = 4, text = stringResource(Res.string.setup_proj_assign_note)) {
        ScreenAssignmentHint()
    }
    InstructionStep(number = 5, text = stringResource(Res.string.setup_proj_step5))
    TipBox(text = stringResource(Res.string.setup_proj_tip))
    TipBox(text = stringResource(Res.string.setup_proj_tip2))
    TipBox(text = stringResource(Res.string.setup_proj_lang_note))
}

/**
 * A sketch of the Screen Assignment card, so instruction 4 points at something recognisable.
 *
 * Deliberately one row of a real-looking table rather than a screenshot: it is built from the same
 * strings the card itself uses, so a renamed column follows it here instead of going stale.
 */
@Composable
private fun ScreenAssignmentHint() {
    WizardMockPanel(
        title = stringResource(Res.string.screen_assignment),
        trailing = {
            Box(
                modifier = Modifier
                    .clip(AppTheme.shapes.chip)
                    .background(AppTheme.colors.primary)
                    .padding(horizontal = spacing10, vertical = spacing02),
            ) {
                Text(
                    text = stringResource(Res.string.identify_screen),
                    style = AppTheme.typography.captionSmall,
                    color = AppTheme.colors.onPrimary,
                )
            }
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing08)) {
            Text(
                text = stringResource(Res.string.detected_screens, SAMPLE_SCREENS),
                style = AppTheme.typography.captionSmall,
                color = AppTheme.colors.onSurfaceVariant,
            )
            Text(
                text = stringResource(Res.string.presenter_windows_count, SAMPLE_SCREENS),
                style = AppTheme.typography.captionSmall,
                color = AppTheme.colors.primary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(spacing06)) {
                MockColumn(
                    stringResource(Res.string.projection_target_display),
                    stringResource(Res.string.projection_auto_display),
                )
                MockColumn(stringResource(Res.string.key_output), stringResource(Res.string.key_output_none))
                MockColumn(stringResource(Res.string.display_mode), stringResource(Res.string.full_screen))
                MockColumn(
                    stringResource(Res.string.content_outputs),
                    stringResource(Res.string.content_outputs_enabled_short, SAMPLE_OUTPUTS_ON, SAMPLE_OUTPUTS_TOTAL),
                )
            }
        }
    }
}

/** One labelled cell of the sample row: the column's name over the value it would hold. */
@Composable
private fun MockColumn(label: String, value: String) {
    Column(modifier = Modifier.width(96.dp), verticalArrangement = Arrangement.spacedBy(spacing02)) {
        Text(
            text = label,
            style = AppTheme.typography.captionSmall,
            color = AppTheme.colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(AppTheme.shapes.swatch)
                .border(1.dp, AppTheme.colors.outlineVariant, AppTheme.shapes.swatch)
                .padding(horizontal = spacing06, vertical = spacing04),
        ) {
            Text(
                text = value,
                style = AppTheme.typography.captionSmall,
                color = AppTheme.colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private const val PROJECTION_INSTRUCTIONS = 5

/** The sample row's figures — one screen, one window, and all but one content type switched on. */
private const val SAMPLE_SCREENS = 1

private const val SAMPLE_OUTPUTS_ON = 15

private const val SAMPLE_OUTPUTS_TOTAL = 16
