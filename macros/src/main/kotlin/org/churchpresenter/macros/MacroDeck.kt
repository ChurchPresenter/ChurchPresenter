package org.churchpresenter.macros

import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import org.churchpresenter.hosanna.composables.surface.LocalContentColor
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.schedule.actionDetail
import org.churchpresenter.schedule.kind
import org.churchpresenter.settings.Macro
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.action_unknown
import org.churchpresenter.strings.generated.resources.cancel
import org.churchpresenter.strings.generated.resources.macros_deck_ask
import org.churchpresenter.strings.generated.resources.macros_deck_empty
import org.churchpresenter.strings.generated.resources.macros_deck_hint
import org.churchpresenter.strings.generated.resources.macros_deck_idle
import org.churchpresenter.strings.generated.resources.macros_deck_last
import org.churchpresenter.strings.generated.resources.macros_deck_open_builder
import org.churchpresenter.strings.generated.resources.macros_deck_run
import org.churchpresenter.strings.generated.resources.macros_deck_running
import org.churchpresenter.strings.generated.resources.macros_deck_step
import org.churchpresenter.strings.generated.resources.macros_deck_stop
import org.churchpresenter.strings.generated.resources.macros_deck_waiting
import org.churchpresenter.strings.generated.resources.macros_deck_continue
import org.churchpresenter.strings.generated.resources.macros_run
import org.churchpresenter.theme.top
import org.churchpresenter.theme.elevationPalette
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12

/** A macro run going on: which macro, the step it is on (from 0) and how many it has. */
data class MacroRunStatus(val macroId: String, val step: Int, val steps: Int) {
    /** How far the run is, 0 to 1. */
    val progress: Float get() = if (steps == 0) 1f else (step + 1).toFloat() / steps
}

/** The macro runs the deck reports: the one going on, the last one finished and one asking to run. */
class MacroDeckRuns(
    val running: MacroRunStatus?,
    val lastRun: String?,
    val asking: Macro?,
    /** What a Wait for operator step shows while it waits for Continue, or null. */
    val waiting: String? = null,
    /** A note a running macro is showing the operator, in place of its step's name; null for none. */
    val note: String? = null,
)

/** What the Macros strip shows: the macros, their runs, the schedule's rows and the keys. */
class MacroDeckState(
    val macros: List<Macro>,
    val runs: MacroDeckRuns,
    /** The schedule's rows, to name what a running step puts up. */
    val rows: List<ScheduleItem>,
    /** The key that runs each macro, by its id -- `⌃⌥1` -- or missing for none. */
    val keyLabels: Map<String, String>,
)

/** What the Macros strip's controls do. */
class MacroDeckActions(
    val onRun: (Macro) -> Unit,
    val onStop: () -> Unit,
    val onConfirm: () -> Unit,
    val onCancelAsk: () -> Unit,
    /** Opens the Macro Builder, with a new macro added when its argument is true. */
    val onOpenBuilder: (Boolean) -> Unit,
    /** Lets a step waiting for the operator run on. */
    val onContinue: () -> Unit = {},
)

/**
 * The Macros strip along the bottom of the main screen: a 48dp key for each macro shown on it, what
 * is running with Stop, the macro waiting for Ask before running, and the Macro Builder.
 */
@Composable
fun MacroStrip(state: MacroDeckState, actions: MacroDeckActions, modifier: Modifier = Modifier) {
    val shape = AppTheme.shapes.card.top()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing12),
        modifier = modifier
            .fillMaxWidth()
            .height(STRIP_HEIGHT)
            .clip(shape)
            .background(AppTheme.colors.surfaceContainer)
            .border(1.dp, AppTheme.colors.outlineVariant, shape)
            .padding(start = spacing12, end = spacing10),
    ) {
        // The main screen's column sets no content color, so the strip sets the theme's own: text
        // left to inherit would otherwise be drawn in black on a dark theme.
        CompositionLocalProvider(LocalContentColor provides AppTheme.colors.onSurface) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing12),
                modifier = Modifier.weight(1f),
            ) {
                StripKeys(state, actions, Modifier.weight(1f, fill = false))
                StripStatus(state, actions)
            }
            if (state.runs.running != null && state.runs.asking == null) {
                SmallKey(onClick = actions.onStop, height = 28.dp, fill = elevationPalette().danger) {
                    Text(
                        stringResource(Res.string.macros_deck_stop),
                        fontSize = AppTheme.typography.captionSmall.fontSize,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            BuilderKey { actions.onOpenBuilder(false) }
        }
    }
}

@Composable
private fun StripKeys(state: MacroDeckState, actions: MacroDeckActions, modifier: Modifier) {
    val shown = state.macros.withIndex().filter { it.value.showInDeck }
    if (shown.isEmpty()) {
        Text(
            stringResource(Res.string.macros_deck_empty),
            style = AppTheme.typography.caption,
            color = AppTheme.colors.onSurfaceVariant,
            modifier = modifier,
        )
        return
    }
    // Room above and below for the keys' lift and shadow, which the scroll would otherwise clip.
    Row(
        horizontalArrangement = Arrangement.spacedBy(spacing06),
        modifier = modifier.horizontalScroll(rememberScrollState()).padding(
            vertical = spacing04, horizontal = spacing02,
        ),
    ) {
        shown.forEach { (index, macro) ->
            val running = state.runs.running?.takeIf { it.macroId == macro.id }
            MacroStripKey(
                name = macro.name,
                icon = macro.icon,
                color = macroColor(macro, index),
                background = macroBackground(macro),
                keyLabel = state.keyLabels[macro.id].orEmpty(),
                progress = running?.progress,
                onClick = { actions.onRun(macro) },
                clickLabel = stringResource(Res.string.macros_deck_run, macro.name),
            )
        }
    }
}

@Composable
private fun StripStatus(state: MacroDeckState, actions: MacroDeckActions) {
    val asking = state.runs.asking
    if (asking != null) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing08),
        ) {
            Text(
                stringResource(Res.string.macros_deck_ask, asking.name),
                fontSize = AppTheme.typography.caption.fontSize,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = STATUS_MAX_WIDTH),
            )
            SmallKey(onClick = actions.onConfirm, height = 28.dp, fill = elevationPalette().accent) {
                Text(stringResource(Res.string.macros_run), fontSize = AppTheme.typography.captionSmall.fontSize,
                    fontWeight = FontWeight.Bold)
            }
            SmallKey(onClick = actions.onCancelAsk, height = 28.dp) {
                Text(stringResource(Res.string.cancel), fontSize = AppTheme.typography.captionSmall.fontSize)
            }
        }
        return
    }
    val waiting = state.runs.waiting
    if (waiting != null) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing08)) {
            Text(
                waiting.ifBlank { stringResource(Res.string.macros_deck_waiting) },
                fontSize = AppTheme.typography.caption.fontSize,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = STATUS_MAX_WIDTH),
            )
            SmallKey(onClick = actions.onContinue, height = 28.dp, fill = elevationPalette().accent) {
                Text(stringResource(Res.string.macros_deck_continue),
                    fontSize = AppTheme.typography.captionSmall.fontSize, fontWeight = FontWeight.Bold)
            }
        }
        return
    }
    val running = state.runs.running
    val runningMacro = running?.let { r -> state.macros.firstOrNull { it.id == r.macroId } }
    Column(verticalArrangement = Arrangement.spacedBy(spacing02), modifier = Modifier.widthIn(max = STATUS_MAX_WIDTH)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing06)) {
            Box(Modifier.size(7.dp).clip(CircleShape)
                .background(if (running != null) AppTheme.colors.success else AppTheme.colors.onSurfaceFaint))
            Text(
                if (runningMacro != null) {
                    stringResource(Res.string.macros_deck_running, runningMacro.name)
                } else {
                    stringResource(Res.string.macros_deck_idle)
                },
                fontSize = AppTheme.typography.captionSmall.fontSize,
                fontWeight = FontWeight.Bold,
                color = if (running != null) AppTheme.colors.success else LocalContentColor.current,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            when {
                running != null && state.runs.note != null -> state.runs.note
                running != null -> runningMacro?.actions?.getOrNull(running.step)
                    ?.let { stepName(it, state.rows) }
                    ?: stringResource(Res.string.macros_deck_step, running.step + 1, running.steps)
                state.runs.lastRun != null -> stringResource(Res.string.macros_deck_last, state.runs.lastRun)
                else -> stringResource(Res.string.macros_deck_hint)
            },
            fontSize = AppTheme.typography.overline.fontSize,
            color = AppTheme.colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The pen that opens the Macro Builder, named in a tooltip above it. */
@Composable
private fun BuilderKey(onClick: () -> Unit) {
    val builder = stringResource(Res.string.macros_deck_open_builder)
    Tooltip(text = builder) {
        IconButton(
            icon = Icons.Outlined.Edit,
            contentDescription = builder,
            onClick = onClick,
            size = IconButtonSize.Small,
            hierarchy = ButtonHierarchy.Primary,
            intent = ButtonIntent.Subtle,
        )
    }
}

private val STRIP_HEIGHT = 64.dp
private val STATUS_MAX_WIDTH = 260.dp

/** What [action] does, as one line: `Show lower third: Guest Speaker`. */
@Composable
internal fun stepName(action: Action, rows: List<ScheduleItem>): String {
    val kind = stringResource(action.kind?.label ?: Res.string.action_unknown)
    val detail = actionDetail(action, rows)
    return if (detail.isBlank()) kind else "$kind: $detail"
}
