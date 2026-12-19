package org.churchpresenter.appsettings

import org.churchpresenter.hosanna.composables.interaction.rowClick
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import org.churchpresenter.theme.DefaultAppShapes
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.setup_wizard_next
import org.churchpresenter.strings.generated.resources.setup_wizard_skip
import org.churchpresenter.strings.generated.resources.setup_step_count
import org.churchpresenter.strings.generated.resources.setup_wizard_back
import org.churchpresenter.strings.generated.resources.setup_wizard_step
import org.churchpresenter.strings.generated.resources.setup_wizard_title
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16
import org.churchpresenter.theme.spacing20
import org.churchpresenter.theme.spacing24

/*
 * The wizard's chrome: the left step rail and the right panel's header and footer.
 *
 * Held apart from SetupWizardDialog.kt because that file is already the eight steps' content and
 * little else; the shell is shared by all of them and changes for different reasons.
 *
 * Every colour here comes from `AppTheme.colors`, never a literal. The wizard is the one
 * window that can be looked at in all ten themes in a row — its own Appearance step invites exactly
 * that — so a hardcoded palette would be visible as a bug within seconds of opening step 2.
 */

private val WIZARD_RAIL_WIDTH = 268.dp
private val RAIL_ROW_SHAPE = DefaultAppShapes.row
private val PANEL_FOOTER_HEIGHT = 72.dp
private val STEP_MARKER_SIZE = 26.dp
private const val PENDING_ALPHA = 0.45f
private const val SELECTED_ROW_TINT = 0.14f

/** The tag a rail row carries, so a test can press step N without matching on its label. */
internal fun setupRailTag(index: Int): String = "setup_rail_$index"

/** One row of the rail: what the step is called, and what the user has chosen on it so far. */
internal data class WizardRailStep(
    val title: String,
    /** The choice made on this step, shown under its title. Null for steps that store nothing. */
    val chosen: String? = null,
)

/**
 * The left rail: a progress bar, then every step as its own row.
 *
 * Rows are clickable. The old wizard could only be walked with Back and Next, which made revisiting
 * a choice five steps back a matter of pressing Back five times; the rail makes the whole sequence
 * addressable, and doubles as the record of what has been chosen.
 */
@Composable
internal fun WizardRail(
    steps: List<WizardRailStep>,
    currentStep: Int,
    onSelectStep: (Int) -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .width(WIZARD_RAIL_WIDTH)
            .fillMaxHeight()
            .background(AppTheme.colors.surfaceContainer),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(start = spacing16, end = spacing16, top = spacing20)) {
            Text(
                text = stringResource(Res.string.setup_wizard_title),
                style = AppTheme.typography.title,
                fontWeight = FontWeight.Bold,
                color = AppTheme.colors.onSurface,
            )
            Text(
                text = stringResource(Res.string.setup_wizard_step, currentStep + 1, steps.size),
                style = AppTheme.typography.captionSmall,
                color = AppTheme.colors.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(14.dp))
            WizardProgressBar(current = currentStep, total = steps.size)
            Spacer(modifier = Modifier.height(16.dp))
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing10),
            verticalArrangement = Arrangement.spacedBy(spacing02),
        ) {
            steps.forEachIndexed { index, step ->
                WizardRailRow(
                    index = index,
                    step = step,
                    selected = index == currentStep,
                    complete = index < currentStep,
                    onClick = { onSelectStep(index) },
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(PANEL_FOOTER_HEIGHT)
                .padding(horizontal = spacing12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StandardButton(
                text = stringResource(Res.string.setup_wizard_skip),
                onClick = onSkip,
                hierarchy = ButtonHierarchy.Tertiary,
                intent = ButtonIntent.Neutral,
            )
        }
    }
}

/** How far through the wizard the user is, as one continuous bar rather than eight dots. */
@Composable
private fun WizardProgressBar(current: Int, total: Int) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(3.dp)
            .clip(CircleShape)
            .background(AppTheme.colors.onSurfaceVariant.copy(alpha = 0.22f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction = (current + 1).toFloat() / total.toFloat())
                .fillMaxHeight()
                .clip(CircleShape)
                .background(AppTheme.colors.primary),
        )
    }
}

@Composable
private fun WizardRailRow(
    index: Int,
    step: WizardRailStep,
    selected: Boolean,
    complete: Boolean,
    onClick: () -> Unit,
) {
    val titleColor = when {
        selected -> AppTheme.colors.onSurface
        complete -> AppTheme.colors.onSurface
        else -> AppTheme.colors.onSurfaceVariant.copy(alpha = PENDING_ALPHA)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RAIL_ROW_SHAPE)
            .background(
                if (selected) {
                    AppTheme.colors.primary.copy(alpha = SELECTED_ROW_TINT)
                } else {
                    Color.Transparent
                },
            )
            .rowClick(onClick = onClick)
            .padding(horizontal = spacing10, vertical = spacing08)
            .testTag(setupRailTag(index)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing10),
    ) {
        WizardStepMarker(index = index, selected = selected, complete = complete)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = step.title,
                style = AppTheme.typography.body,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = titleColor,
            )
            if (step.chosen != null) {
                Text(
                    text = step.chosen,
                    style = AppTheme.typography.captionSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = AppTheme.colors.onSurfaceVariant,
                )
            }
        }
    }
}

/** The numbered disc beside a rail row — a tick once the step is behind the user. */
@Composable
private fun WizardStepMarker(index: Int, selected: Boolean, complete: Boolean) {
    val filled = selected || complete
    Box(
        modifier = Modifier
            .size(STEP_MARKER_SIZE)
            .clip(CircleShape)
            .background(
                if (filled) {
                    AppTheme.colors.primary
                } else {
                    AppTheme.colors.onSurfaceVariant.copy(alpha = 0.12f)
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (complete) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
                tint = AppTheme.colors.onPrimary,
            )
        } else {
            Text(
                text = "${index + 1}",
                fontSize = AppTheme.typography.captionSmall.fontSize,
                fontWeight = FontWeight.Bold,
                color = if (filled) {
                    AppTheme.colors.onPrimary
                } else {
                    AppTheme.colors.onSurfaceVariant.copy(alpha = PENDING_ALPHA)
                },
            )
        }
    }
}

/**
 * The panel's title block: the step's icon, its name and its one-line description.
 *
 * [instructionCount] draws the pill on the right that says how many numbered instructions follow,
 * so a step that is a list announces its own length before it is read. Steps that are not lists
 * pass null.
 */
@Composable
internal fun WizardPanelHeader(
    icon: ImageVector,
    title: String,
    subtitle: String,
    instructionCount: Int? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(spacing16),
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(AppTheme.shapes.feature)
                .background(AppTheme.colors.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(25.dp),
                tint = AppTheme.colors.primary,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = AppTheme.typography.headline,
                fontWeight = FontWeight.Bold,
                color = AppTheme.colors.onSurface,
            )
            Text(
                text = subtitle,
                style = AppTheme.typography.body,
                color = AppTheme.colors.onSurfaceVariant,
            )
        }
        if (instructionCount != null) {
            Box(
                modifier = Modifier
                    .clip(AppTheme.shapes.chip)
                    .background(AppTheme.colors.primary.copy(alpha = 0.16f))
                    .padding(horizontal = spacing08, vertical = spacing04),
            ) {
                Text(
                    text = stringResource(Res.string.setup_step_count, instructionCount),
                    style = AppTheme.typography.captionSmall,
                    fontWeight = FontWeight.Bold,
                    color = AppTheme.colors.primary,
                )
            }
        }
    }
}

/**
 * The bar under every step: Back on the left, the step's own status in the middle, Continue on the
 * right. [status] is what that step wants to report — a language count, a theme count, whether VLC
 * was found — and is empty on steps with nothing to say.
 */
@Composable
internal fun WizardPanelFooter(
    canGoBack: Boolean,
    isLastStep: Boolean,
    status: String,
    continueLabel: String,
    onBack: () -> Unit,
    onContinue: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(PANEL_FOOTER_HEIGHT)
            .padding(horizontal = spacing24),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (canGoBack) {
            StandardButton(
                text = stringResource(Res.string.setup_wizard_back),
                onClick = onBack,
                hierarchy = ButtonHierarchy.Secondary,
                intent = ButtonIntent.Neutral,
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        if (status.isNotEmpty()) {
            Text(
                text = status,
                style = AppTheme.typography.captionStrong,
                color = AppTheme.colors.onSurfaceVariant,
                modifier = Modifier.padding(end = spacing12),
            )
        }
        StandardButton(
            text = if (isLastStep) continueLabel else stringResource(Res.string.setup_wizard_next),
            onClick = onContinue,
        )
    }
}

/** A bordered block that mimics a piece of the real UI the instructions are pointing at. */
@Composable
internal fun WizardMockPanel(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppTheme.shapes.row)
            .border(1.dp, AppTheme.colors.outlineVariant, AppTheme.shapes.row)
            .background(AppTheme.colors.surfaceContainer),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(AppTheme.colors.surfaceContainerHigh)
                .padding(horizontal = spacing12, vertical = spacing08),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.width(3.dp).height(13.dp).background(AppTheme.colors.primary))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                style = AppTheme.typography.captionStrong,
                fontWeight = FontWeight.Bold,
                color = AppTheme.colors.onSurface,
            )
            if (trailing != null) {
                Spacer(modifier = Modifier.weight(1f))
                trailing()
            }
        }
        Box(modifier = Modifier.fillMaxWidth().padding(spacing12)) { content() }
    }
}
