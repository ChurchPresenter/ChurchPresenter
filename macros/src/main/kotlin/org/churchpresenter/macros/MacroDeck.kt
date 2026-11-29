package org.churchpresenter.macros

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalContentColor
import org.churchpresenter.theme.elevationPalette
import org.churchpresenter.strings.generated.resources.action_unknown
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.schedule.kind
import org.churchpresenter.schedule.actionDetail
import org.churchpresenter.core.models.schedule.ScheduleItem
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.churchpresenter.settings.Macro
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.cancel
import org.churchpresenter.strings.generated.resources.macros_deck_ask
import org.churchpresenter.strings.generated.resources.macros_deck_collapse
import org.churchpresenter.strings.generated.resources.macros_deck_empty
import org.churchpresenter.strings.generated.resources.macros_deck_expand
import org.churchpresenter.strings.generated.resources.macros_deck_hint
import org.churchpresenter.strings.generated.resources.macros_deck_idle
import org.churchpresenter.strings.generated.resources.macros_deck_last
import org.churchpresenter.strings.generated.resources.macros_deck_new
import org.churchpresenter.strings.generated.resources.macros_deck_open_builder
import org.churchpresenter.strings.generated.resources.macros_deck_run
import org.churchpresenter.strings.generated.resources.macros_deck_running
import org.churchpresenter.strings.generated.resources.macros_deck_running_dot
import org.churchpresenter.strings.generated.resources.macros_deck_step
import org.churchpresenter.strings.generated.resources.macros_deck_stop
import org.churchpresenter.strings.generated.resources.macros_run
import org.churchpresenter.strings.generated.resources.macros_title
import org.churchpresenter.theme.AppShape
import org.churchpresenter.theme.components.GhostButton
import org.churchpresenter.theme.components.KeyIconButton
import org.churchpresenter.theme.components.RaisedButton
import org.jetbrains.compose.resources.stringResource

/** A macro run going on: which macro, the step it is on (from 0) and how many it has. */
data class MacroRunStatus(val macroId: String, val step: Int, val steps: Int) {
    /** How far the run is, 0 to 1. */
    val progress: Float get() = if (steps == 0) 1f else (step + 1).toFloat() / steps
}

/** The macro runs the deck reports: the one going on, the last one finished and one asking to run. */
class MacroDeckRuns(val running: MacroRunStatus?, val lastRun: String?, val asking: Macro?)

/** What the Macros deck shows: the macros, their runs, whether it is open, the rows and the keys. */
class MacroDeckState(
    val macros: List<Macro>,
    val runs: MacroDeckRuns,
    val expanded: Boolean,
    /** The schedule's rows, to name what a running step puts up. */
    val rows: List<ScheduleItem>,
    /** The key that runs each macro, by its id -- `⌃⌥1` -- or missing for none. */
    val keyLabels: Map<String, String>,
)

/** What the Macros deck's controls do. */
class MacroDeckActions(
    val onRun: (Macro) -> Unit,
    val onStop: () -> Unit,
    val onConfirm: () -> Unit,
    val onCancelAsk: () -> Unit,
    val onExpandedChange: (Boolean) -> Unit,
    /** Opens the Macro Builder, with a new macro added when its argument is true. */
    val onOpenBuilder: (Boolean) -> Unit,
)

/**
 * The Macros deck under the live preview: a key for each macro shown on it, three to a row, and a
 * status bar saying what is running, with Stop. Folds to its header.
 */
@Composable
fun MacroDeck(state: MacroDeckState, actions: MacroDeckActions, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(12.dp),
    ) {
        // The main screen's column sets no content color, so the deck sets the theme's own: text
        // left to inherit would otherwise be drawn in black on a dark theme.
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            DeckHeader(state, actions)
            if (state.expanded) {
                DeckKeys(state, actions)
                DeckStatus(state, actions)
            }
        }
    }
}

@Composable
private fun DeckHeader(state: MacroDeckState, actions: MacroDeckActions) {
    val shown = state.macros.count { it.showInDeck }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        val toggle = stringResource(
            if (state.expanded) Res.string.macros_deck_collapse else Res.string.macros_deck_expand,
        )
        KeyIconButton(
            onClick = { actions.onExpandedChange(!state.expanded) },
            modifier = Modifier.size(30.dp).semantics { contentDescription = toggle },
        ) {
            Icon(
                Icons.Outlined.ExpandMore,
                contentDescription = null,
                modifier = Modifier.size(16.dp).rotate(if (state.expanded) 0f else COLLAPSED_ROTATION),
            )
        }
        Icon(
            Icons.Outlined.Bolt,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
        )
        Text(stringResource(Res.string.macros_title), fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text(
            shown.toString(),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
        if (!state.expanded && state.runs.running != null) {
            val dot = stringResource(Res.string.macros_deck_running_dot)
            Box(Modifier.size(8.dp).clip(CircleShape).background(RUNNING_GREEN).semantics { contentDescription = dot })
        }
        Spacer(Modifier.weight(1f))
        HeaderKey(Icons.Outlined.Edit, stringResource(Res.string.macros_deck_open_builder)) {
            actions.onOpenBuilder(false)
        }
        HeaderKey(Icons.Outlined.Add, stringResource(Res.string.macros_deck_new)) { actions.onOpenBuilder(true) }
    }
}

@Composable
private fun DeckKeys(state: MacroDeckState, actions: MacroDeckActions) {
    val shown = state.macros.withIndex().filter { it.value.showInDeck }
    if (shown.isEmpty()) {
        Text(
            stringResource(Res.string.macros_deck_empty),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(9.dp),
        modifier = Modifier.heightIn(max = DECK_MAX_HEIGHT).verticalScroll(rememberScrollState()).padding(2.dp),
    ) {
        shown.chunked(KEYS_PER_ROW).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                row.forEach { (index, macro) ->
                    val running = state.runs.running?.takeIf { it.macroId == macro.id }
                    MacroKey(
                        name = macro.name,
                        icon = macro.icon,
                        color = macroColor(macro, index),
                        keyLabel = state.keyLabels[macro.id].orEmpty(),
                        progress = running?.progress,
                        onClick = { actions.onRun(macro) },
                        clickLabel = stringResource(Res.string.macros_deck_run, macro.name),
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat(KEYS_PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun DeckStatus(state: MacroDeckState, actions: MacroDeckActions) {
    val shape = RoundedCornerShape(8.dp)
    val running = state.runs.running
    val runningMacro = running?.let { r -> state.macros.firstOrNull { it.id == r.macroId } }
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape).padding(10.dp),
    ) {
        val asking = state.runs.asking
        if (asking != null) {
            Text(
                stringResource(Res.string.macros_deck_ask, asking.name),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RaisedButton(onClick = actions.onConfirm, shape = AppShape(7.dp)) {
                    Text(stringResource(Res.string.macros_run), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                GhostButton(onClick = actions.onCancelAsk, shape = AppShape(7.dp)) {
                    Text(stringResource(Res.string.cancel), fontSize = 12.sp)
                }
            }
            return@Column
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(if (running != null) RUNNING_GREEN else IDLE_GREY))
            Text(
                if (runningMacro != null) {
                    stringResource(Res.string.macros_deck_running, runningMacro.name)
                } else {
                    stringResource(Res.string.macros_deck_idle)
                },
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            // The design's red Stop: the theme's danger key, as its destructive buttons are.
            SmallKey(onClick = actions.onStop, height = 24.dp, fill = elevationPalette().danger) {
                Text(stringResource(Res.string.macros_deck_stop), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Text(
            when {
                running != null -> runningMacro?.actions?.getOrNull(running.step)
                    ?.let { stepName(it, state.rows) }
                    ?: stringResource(Res.string.macros_deck_step, running.step + 1, running.steps)
                state.runs.lastRun != null -> stringResource(Res.string.macros_deck_last, state.runs.lastRun)
                else -> stringResource(Res.string.macros_deck_hint)
            },
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private const val KEYS_PER_ROW = 3
private const val COLLAPSED_ROTATION = -90f
private val DECK_MAX_HEIGHT = 420.dp
private val RUNNING_GREEN = Color(0xFF3FD08A)
private val IDLE_GREY = Color(0xFF6B6B6B)

/** One of the square keys in the deck's header: an icon, named for screen readers. */
@Composable
private fun HeaderKey(icon: ImageVector, description: String, onClick: () -> Unit) {
    SmallKey(onClick = onClick, height = 28.dp, description = description, modifier = Modifier.width(28.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp))
    }
}

/** What [action] does, as one line: `Show lower third: Guest Speaker`. */
@Composable
internal fun stepName(action: Action, rows: List<ScheduleItem>): String {
    val kind = stringResource(action.kind?.label ?: Res.string.action_unknown)
    val detail = actionDetail(action, rows)
    return if (detail.isBlank()) kind else "$kind: $detail"
}
