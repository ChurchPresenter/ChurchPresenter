package org.churchpresenter.calendar.ui

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import org.churchpresenter.hosanna.composables.model.NumberRange
import org.churchpresenter.hosanna.composables.field.NumberField
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import org.churchpresenter.calendar.generated.resources.Res
import org.churchpresenter.calendar.generated.resources.calendar_duration_hint
import org.churchpresenter.calendar.generated.resources.calendar_timing_at_end
import org.churchpresenter.calendar.generated.resources.calendar_timing_blank
import org.churchpresenter.calendar.generated.resources.calendar_timing_cued
import org.churchpresenter.calendar.generated.resources.calendar_timing_times_hint_long
import org.churchpresenter.calendar.generated.resources.calendar_timing_own_hint
import org.churchpresenter.calendar.generated.resources.calendar_timing_next_hint
import org.churchpresenter.calendar.generated.resources.calendar_timing_loop_hint
import org.churchpresenter.calendar.generated.resources.calendar_timing_hold_hint
import org.churchpresenter.calendar.generated.resources.calendar_timing_cued_hint
import org.churchpresenter.calendar.generated.resources.calendar_timing_follows
import org.churchpresenter.calendar.generated.resources.calendar_timing_follows_hint
import org.churchpresenter.calendar.generated.resources.calendar_timing_blank_hint
import org.churchpresenter.calendar.generated.resources.calendar_timing_before
import org.churchpresenter.calendar.generated.resources.calendar_timing_hold
import org.churchpresenter.calendar.generated.resources.calendar_timing_loop
import org.churchpresenter.calendar.generated.resources.calendar_timing_minus
import org.churchpresenter.calendar.generated.resources.calendar_timing_next
import org.churchpresenter.calendar.generated.resources.calendar_timing_on_time
import org.churchpresenter.calendar.generated.resources.calendar_timing_once
import org.churchpresenter.calendar.generated.resources.calendar_timing_or
import org.churchpresenter.calendar.generated.resources.calendar_timing_own
import org.churchpresenter.calendar.generated.resources.calendar_timing_repeats
import org.churchpresenter.calendar.generated.resources.calendar_timing_runs
import org.churchpresenter.calendar.generated.resources.calendar_timing_starts
import org.churchpresenter.calendar.generated.resources.calendar_timing_usually_hint
import org.churchpresenter.calendar.generated.resources.calendar_usually
import org.churchpresenter.calendar.model.clockText
import org.churchpresenter.calendar.model.formatDuration
import org.churchpresenter.calendar.model.parseStoredTime
import org.churchpresenter.core.models.schedule.RowEnd
import org.jetbrains.compose.resources.stringResource
import java.time.LocalTime
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.chip.FilterChip
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing08

/** The start chips, in minutes before the service; `0` is on time. */
private val START_OFFSETS = listOf(60, 45, 30, 20, 15, 10, 5, 0)

/** The run-length chips, in seconds. */
private val RUN_CHOICES = listOf(300, 900, 1800, 2700, 3600)

private val REPEAT_CHOICES = listOf(1, 0, 2, 3)
private val LABEL_COLUMN = 58.dp
private val FIELD_WIDTH = 84.dp
private val NUMBER_FIELD = 72.dp

/** A line's height in a row with a field (the kit's compact field), and in one of chips only. */
private val FIELD_LINE = 36.dp
private val CHIP_LINE = 28.dp
private const val DISABLED_ALPHA = 0.35f
private const val SECONDS_PER_MINUTE = 60
private const val SECONDS_PER_HOUR = 3600
private const val MAX_MINUTES_BEFORE = 999.0
private const val MAX_REPEATS = 99.0

/**
 * The panel under the picker's list: **Starts**, **Runs**, **Repeats**, **At end** -- the design's
 * four rows. Every change goes straight out through [onChange]; the caller decides whether that
 * lands on a row now (editing) or waits for the pick (adding).
 */
@Composable
fun TimingPanel(
    draft: TimingDraft,
    serviceStartTime: String,
    onChange: (TimingDraft) -> Unit,
    modifier: Modifier = Modifier,
    /** False for a row that has no timing -- a section heading: drawn dimmed and inert. */
    enabled: Boolean = true,
    /** What the row has actually taken on screen, offered as a **Runs** choice; null when unknown. */
    measuredSeconds: Int? = null,
) {
    val use24Hour = LocalUse24HourClock.current
    val start = parseStoredTime(serviceStartTime)
    val pickedStart = draft.startTime()
    Column(
        verticalArrangement = Arrangement.spacedBy(spacing08),
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .then(if (enabled) Modifier else Modifier.swallowClicks()),
    ) {
        StartRows(draft = draft, start = start, pickedStart = pickedStart, use24Hour = use24Hour, onChange = onChange)
        RunRows(draft = draft, measuredSeconds = measuredSeconds, onChange = onChange)
        RepeatRows(draft = draft, onChange = onChange)
        EndRow(draft = draft, onChange = onChange)
    }
}

@Composable
private fun StartRows(
    draft: TimingDraft,
    start: LocalTime?,
    pickedStart: LocalTime?,
    use24Hour: Boolean,
    onChange: (TimingDraft) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(spacing08)) {
        TimingRow(label = stringResource(Res.string.calendar_timing_starts)) {
            TimingChip(
                label = stringResource(Res.string.calendar_timing_cued),
                hint = stringResource(Res.string.calendar_timing_cued_hint),
                selected = draft.startText.isBlank() && !draft.followsPrevious,
                onClick = { onChange(draft.copy(startText = "", followsPrevious = false)) },
            )
            TimingChip(
                label = stringResource(Res.string.calendar_timing_follows),
                hint = stringResource(Res.string.calendar_timing_follows_hint),
                selected = draft.followsPrevious && draft.startText.isBlank(),
                onClick = { onChange(draft.copy(startText = "", followsPrevious = true)) },
            )
            if (start != null) {
                START_OFFSETS.forEach { minutes ->
                    val at = start.minusMinutes(minutes.toLong())
                    TimingChip(
                        label = if (minutes == 0) {
                            stringResource(Res.string.calendar_timing_on_time)
                        } else {
                            stringResource(Res.string.calendar_timing_minus, minutes)
                        },
                        // The clock time the offset works out to: the chips are relative, the
                        // service moves, and a hover answers "so when is that?" without arithmetic.
                        hint = clockText(at, use24Hour),
                        selected = pickedStart == at,
                                onClick = {
                            onChange(draft.copy(startText = clockText(at, use24Hour), followsPrevious = false))
                        },
                    )
                }
                // Any other offset, typed: the chips stop at 60 and step in fives.
                // Shows the picked offset; 0 is on time, as its chip says.
                NumberField(
                    value = pickedStart
                        ?.let { start.toSecondOfDay() - it.toSecondOfDay() }
                        ?.takeIf { it >= 0 }
                        ?.let { (it / SECONDS_PER_MINUTE).toDouble() }
                        ?: 0.0,
                    onValueChange = { minutes ->
                        onChange(
                            draft.copy(
                                startText = clockText(start.minusMinutes(minutes.toLong()), use24Hour),
                                followsPrevious = false,
                            )
                        )
                    },
                    label = "",
                    range = NumberRange(0.0, MAX_MINUTES_BEFORE),
                    actions = countActions(),
                    modifier = Modifier.width(NUMBER_FIELD),
                )
                Text(
                    text = stringResource(Res.string.calendar_timing_before),
                    style = AppTheme.typography.caption.copy(fontSize = AppTheme.typography.overline.fontSize),
                    color = AppTheme.colors.onSurfaceVariant,
                )
            }
            OrField(
                value = draft.startText,
                placeholder = clockText(start ?: LocalTime.NOON, use24Hour),
                onValueChange = { onChange(draft.copy(startText = it)) },
                errorBorder = draft.startText.isNotBlank() && pickedStart == null,
            )
        }
    }
}

@Composable
private fun RunRows(draft: TimingDraft, measuredSeconds: Int?, onChange: (TimingDraft) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(spacing08)) {
        TimingRow(label = stringResource(Res.string.calendar_timing_runs)) {
            TimingChip(
                label = stringResource(Res.string.calendar_timing_own),
                hint = stringResource(Res.string.calendar_timing_own_hint),
                selected = draft.durationText.isBlank(),
                onClick = { onChange(draft.copy(durationText = "")) },
            )
            // What it has actually taken here, first among the choices: the one length that is
            // about this row rather than a round number.
            if (measuredSeconds != null) {
                TimingChip(
                    label = stringResource(Res.string.calendar_usually, formatDuration(measuredSeconds)),
                    hint = stringResource(Res.string.calendar_timing_usually_hint),
                    selected = draft.runSeconds() == measuredSeconds,
                        onClick = { onChange(draft.copy(durationText = formatDuration(measuredSeconds))) },
                )
            }
            RUN_CHOICES.forEach { seconds ->
                TimingChip(
                    label = runChipLabel(seconds),
                    selected = draft.runSeconds() == seconds,
                    onClick = { onChange(draft.copy(durationText = formatDuration(seconds))) },
                )
            }
            OrField(
                value = draft.durationText,
                placeholder = stringResource(Res.string.calendar_duration_hint),
                onValueChange = { onChange(draft.copy(durationText = it)) },
                errorBorder = draft.durationText.isNotBlank() && draft.runSeconds() == null,
            )
        }
    }
}

@Composable
private fun RepeatRows(draft: TimingDraft, onChange: (TimingDraft) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(spacing08)) {
        TimingRow(label = stringResource(Res.string.calendar_timing_repeats)) {
            REPEAT_CHOICES.forEach { count ->
                TimingChip(
                    label = when (count) {
                        1 -> stringResource(Res.string.calendar_timing_once)
                        0 -> stringResource(Res.string.calendar_timing_loop)
                        else -> count.toString()
                    },
                    hint = stringResource(
                        if (count == 0) {
                            Res.string.calendar_timing_loop_hint
                        } else {
                            Res.string.calendar_timing_times_hint_long
                        },
                        count,
                    ),
                    selected = draft.repeats == count,
                    onClick = {
                        onChange(draft.copy(repeats = count, repeatsText = if (count > 1) count.toString() else ""))
                    },
                )
            }
            // Loop (0) has its own chip; the field counts from once.
            NumberField(
                value = draft.repeats.coerceAtLeast(1).toDouble(),
                onValueChange = { value ->
                    val count = value.toInt()
                    onChange(draft.copy(repeats = count, repeatsText = if (count > 1) count.toString() else ""))
                },
                label = "",
                range = NumberRange(1.0, MAX_REPEATS),
                actions = countActions(),
                modifier = Modifier.width(NUMBER_FIELD),
            )
        }
    }
}

@Composable
private fun EndRow(draft: TimingDraft, onChange: (TimingDraft) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(spacing08)) {
        TimingRow(label = stringResource(Res.string.calendar_timing_at_end), fields = false) {
            listOf(RowEnd.HOLD, RowEnd.NEXT, RowEnd.BLANK).forEach { end ->
                TimingChip(
                    label = stringResource(
                        when (end) {
                            RowEnd.NEXT -> Res.string.calendar_timing_next
                            RowEnd.BLANK -> Res.string.calendar_timing_blank
                            else -> Res.string.calendar_timing_hold
                        }
                    ),
                    hint = stringResource(
                        when (end) {
                            RowEnd.NEXT -> Res.string.calendar_timing_next_hint
                            RowEnd.BLANK -> Res.string.calendar_timing_blank_hint
                            else -> Res.string.calendar_timing_hold_hint
                        }
                    ),
                    selected = draft.atEnd == end,
                    onClick = { onChange(draft.copy(atEnd = end)) },
                )
            }
        }
    }
}

/**
 * Takes every pointer event, so a dimmed panel's chips cannot be pressed.
 *
 * In the initial pass, and consumed: the main pass reaches the chips first, so merely watching
 * the events there let every click through to them.
 */
private fun Modifier.swallowClicks(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }
}

/** `5m` … `1h`, as the design labels the run chips. */
private fun runChipLabel(seconds: Int): String =
    if (seconds >= SECONDS_PER_HOUR) "${seconds / SECONDS_PER_HOUR}h" else "${seconds / SECONDS_PER_MINUTE}m"

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimingRow(label: String, fields: Boolean = true, chips: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.Top) {
        // The label sits level with the first line: as tall as a field where the row has one,
        // as a chip where it has only chips.
        Box(
            Modifier.width(LABEL_COLUMN).height(if (fields) FIELD_LINE else CHIP_LINE),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = label.uppercase(),
                style = overlineStyle().copy(fontSize = AppTheme.typography.micro.fontSize),
                color = AppTheme.colors.onSurfaceVariant.copy(alpha = 0.75f),
            )
        }
        // Chips and fields are different heights; each line centers them on one another.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(spacing04),
            verticalArrangement = Arrangement.spacedBy(spacing04),
            itemVerticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
        ) {
            chips()
        }
    }
}

/** `or [ 9:45 AM ]` at the end of a chip row: the typed alternative to the chips. */
@Composable
private fun OrField(value: String, placeholder: String, onValueChange: (String) -> Unit, errorBorder: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing04)) {
        Text(
            text = stringResource(Res.string.calendar_timing_or),
            style = AppTheme.typography.caption.copy(fontSize = AppTheme.typography.overline.fontSize),
            color = AppTheme.colors.onSurfaceVariant,
        )
        TextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.width(FIELD_WIDTH),
            placeholder = placeholder,
            invalid = errorBorder,
        )
    }
}

/** One chip of the panel: the picker's chip, in the automation color when [accent]. */
@Composable
private fun TimingChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    /** What the chip does, on hover -- for a chip whose label is an offset or a word like `Loop`. */
    hint: String = "",
) {
    Tooltip(hint, enabled = hint.isNotEmpty()) {
        FilterChip(label = label, selected = selected, onSelectedChange = { onClick() })
    }
}
