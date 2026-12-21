package org.churchpresenter.calendar.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.PointerMatcher
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.onClick
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.churchpresenter.calendar.generated.resources.Res
import org.churchpresenter.calendar.generated.resources.calendar_all_manual
import org.churchpresenter.calendar.generated.resources.calendar_arm_tip
import org.churchpresenter.calendar.generated.resources.calendar_armed
import org.churchpresenter.calendar.generated.resources.calendar_armed_off
import org.churchpresenter.calendar.generated.resources.calendar_auto_start_one
import org.churchpresenter.calendar.generated.resources.calendar_auto_starts
import org.churchpresenter.calendar.generated.resources.calendar_copy_service_tip
import org.churchpresenter.calendar.generated.resources.calendar_lay_out_times_tip
import org.churchpresenter.calendar.generated.resources.calendar_needs_attention
import org.churchpresenter.calendar.generated.resources.calendar_needs_attention_one
import org.churchpresenter.calendar.generated.resources.calendar_needs_attention_tip
import org.churchpresenter.calendar.generated.resources.calendar_run_clock
import org.churchpresenter.calendar.generated.resources.calendar_run_clock_reset
import org.churchpresenter.calendar.generated.resources.calendar_run_clock_tip
import org.churchpresenter.calendar.generated.resources.calendar_run_clock_tip_stepped
import org.churchpresenter.calendar.generated.resources.calendar_run_meta
import org.churchpresenter.calendar.generated.resources.calendar_save_template_tip
import org.churchpresenter.calendar.model.PlannedService
import org.churchpresenter.calendar.model.clockText
import org.churchpresenter.calendar.model.parseStoredTime
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.chip.ActionChip
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.ChipSize
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.hosanna.composables.model.SwitchLayout
import org.churchpresenter.hosanna.composables.selection.Switch
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_close
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.elevationPalette
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import java.time.LocalTime
import org.churchpresenter.icons.generated.resources.Res as IconRes

/**
 * The pane's header, as the design has it: the service's span (`10:00 – 11:09 AM · 69 min`), then
 * the clock chip and the arm switch, then -- past a rule -- **Copy** and **Template**, the two
 * things done to a run of show as a whole rather than to a row.
 *
 * The clock chip is what the cues' `Fired` / `Next` marks are judged against. It reads the wall
 * clock when the service is today, and can be stepped by hand to walk through the timeline of any
 * service in advance -- which is how a Sunday's cues get checked on a Wednesday.
 */
@Composable
internal fun RunOfShowHeader(
    service: PlannedService,
    now: LocalTime?,
    previewing: Boolean,
    actions: RunOfShowHeaderActions,
    /** How many rows will not go on screen on the day -- see `preflight`. Zero draws nothing. */
    problemCount: Int = 0,
) {
    val scheme = AppTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing06),
        modifier = Modifier
            .fillMaxWidth()
            .height(CalendarMetrics.sectionHeaderHeight)
            .padding(horizontal = spacing12),
    ) {
        Text(
            text = runMeta(service),
            style = AppTheme.typography.caption.copy(fontSize = AppTheme.typography.overline.fontSize),
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        if (problemCount > 0) AttentionChip(count = problemCount)
        ClockChip(
            now = now,
            previewing = previewing,
            onStep = actions.onClockStep,
            onReset = actions.onClockReset,
        )
        ArmSwitch(armed = service.armed, onArmed = actions.onArmed)
        HeaderIcon(
            icon = Icons.Filled.Timeline,
            tooltip = stringResource(Res.string.calendar_lay_out_times_tip),
            intent = ButtonIntent.Warning,
            onClick = actions.onLayOutTimes,
        )
        Box(Modifier.width(1.dp).height(HEADER_RULE_HEIGHT).background(scheme.outlineVariant))
        HeaderIcon(
            icon = Icons.Filled.ContentCopy,
            tooltip = stringResource(Res.string.calendar_copy_service_tip),
            intent = ButtonIntent.Neutral,
            onClick = actions.onCopy,
        )
        HeaderIcon(
            icon = Icons.Filled.Dashboard,
            tooltip = stringResource(Res.string.calendar_save_template_tip),
            intent = ButtonIntent.Neutral,
            onClick = actions.onSaveTemplate,
        )
    }
}

/**
 * `Run clock` until there is one; then the time, in the automation color. Clicking steps it on.
 *
 * A stepped clock carries an × to put it back: the right-click that used to be the only way out
 * left a preview time on screen with nothing saying how to clear it, and switching days was the
 * only escape. Right-click still works.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ClockChip(now: LocalTime?, previewing: Boolean, onStep: () -> Unit, onReset: () -> Unit) {
    val hint = if (previewing) Res.string.calendar_run_clock_tip_stepped else Res.string.calendar_run_clock_tip
    val clockName = stringResource(Res.string.calendar_run_clock)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing02)) {
        Tooltip(stringResource(hint)) {
            ActionChip(
                label = now?.let { clockText(it, LocalUse24HourClock.current) }
                    ?: stringResource(Res.string.calendar_run_clock),
                onClick = onStep,
                modifier = Modifier
                    .onClick(matcher = PointerMatcher.mouse(PointerButton.Secondary), onClick = onReset)
                    .semantics { contentDescription = clockName },
                icon = rememberVectorPainter(Icons.Filled.Schedule),
                size = ChipSize.Small,
            )
        }
        if (previewing) {
            IconButton(
                icon = painterResource(IconRes.drawable.ic_close),
                contentDescription = stringResource(Res.string.calendar_run_clock_reset),
                onClick = onReset,
                size = IconButtonSize.Small,
                hierarchy = ButtonHierarchy.Tertiary,
                intent = ButtonIntent.Neutral,
            )
        }
    }
}

/** `Armed` and the switch that arms or disarms every cue at once. */
@Composable
private fun ArmSwitch(armed: Boolean, onArmed: (Boolean) -> Unit) {
    val tip = stringResource(Res.string.calendar_arm_tip)
    Tooltip(tip) {
        Switch(
            checked = armed,
            onCheckedChange = onArmed,
            label = stringResource(if (armed) Res.string.calendar_armed else Res.string.calendar_armed_off),
            modifier = Modifier.semantics { contentDescription = tip },
            description = null,
            layout = SwitchLayout.Inline,
            compact = true,
        )
    }
}

/**
 * One of the header's small raised icon keys, at the design's 21dp.
 *
 * [tooltip] is both the hover hint and the accessible name: an icon this small says nothing about
 * itself, and Copy and Template were reaching the screen with neither.
 */
@Composable
private fun HeaderIcon(icon: ImageVector, tooltip: String, intent: ButtonIntent, onClick: () -> Unit) {
    Tooltip(tooltip) {
        IconButton(
            icon = rememberVectorPainter(icon),
            contentDescription = tooltip,
            onClick = onClick,
            size = IconButtonSize.Small,
            intent = intent,
        )
    }
}

/**
 * `10:00 – 11:09 AM · 69 min · 3 auto starts`, or the item count when nothing has a planned
 * length yet.
 */
@Composable
private fun runMeta(service: PlannedService): String {
    val total = service.plannedTotalSeconds()
    val start = parseStoredTime(service.startTime)
    val auto = when (val count = service.autoStartCount()) {
        0 -> stringResource(Res.string.calendar_all_manual)
        1 -> stringResource(Res.string.calendar_auto_start_one)
        else -> stringResource(Res.string.calendar_auto_starts, count)
    }
    // "0 min" would be noise on a service nobody has estimated yet.
    if (total == 0 || start == null) return itemCountLabel(service.contentItems().size) + " · " + auto
    val use24Hour = LocalUse24HourClock.current
    return stringResource(
        Res.string.calendar_run_meta,
        clockText(start, use24Hour),
        clockText(start.plusSeconds(total.toLong()), use24Hour),
        total / SECONDS_PER_MINUTE,
    ) + " · " + auto
}

/** `2 rows need attention` -- the count of rows the pre-flight check marked, in the plan's own red. */
@Composable
private fun AttentionChip(count: Int) {
    // A badge, not a control: flat, in the palette's danger colors, whose red clears 4.5:1 where the
    // raw error red on its own tint does not.
    val danger = elevationPalette().danger
    Tooltip(stringResource(Res.string.calendar_needs_attention_tip)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing04),
            modifier = Modifier
                .height(HEADER_ACTION_HEIGHT)
                .clip(AppTheme.shapes.row)
                .background(danger.bottom)
                .padding(horizontal = spacing06),
        ) {
            Icon(Icons.Filled.Warning, contentDescription = null, tint = danger.ink, modifier = Modifier.size(10.dp))
            Text(
                text = if (count == 1) {
                    stringResource(Res.string.calendar_needs_attention_one)
                } else {
                    stringResource(Res.string.calendar_needs_attention, count)
                },
                style = AppTheme.typography.captionSmall.copy(fontSize = AppTheme.typography.micro.fontSize),
                fontWeight = FontWeight.Bold,
                color = danger.ink,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

private const val SECONDS_PER_MINUTE = 60
private val HEADER_ACTION_HEIGHT = 21.dp
private val HEADER_RULE_HEIGHT = 14.dp
