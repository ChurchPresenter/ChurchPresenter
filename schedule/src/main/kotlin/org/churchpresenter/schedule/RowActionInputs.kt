package org.churchpresenter.schedule

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import java.util.Locale
import org.churchpresenter.hosanna.composables.field.NumberField
import org.churchpresenter.hosanna.composables.field.TimeField
import org.churchpresenter.hosanna.composables.model.NumberFieldActions
import org.churchpresenter.hosanna.composables.model.NumberRange
import org.churchpresenter.hosanna.composables.model.TimeFieldActions
import org.churchpresenter.hosanna.composables.model.TimeFieldLabels
import org.churchpresenter.showcontrol.parseTimeOfDay
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.action_field_time
import org.churchpresenter.strings.generated.resources.preview_layout_done
import org.churchpresenter.strings.generated.resources.time_field_hour
import org.churchpresenter.strings.generated.resources.time_field_minute
import org.churchpresenter.strings.generated.resources.time_field_now
import org.churchpresenter.strings.generated.resources.time_field_period
import org.churchpresenter.strings.generated.resources.timer_am
import org.churchpresenter.strings.generated.resources.timer_pm
import org.churchpresenter.strings.generated.resources.value_dialog_decrease
import org.churchpresenter.strings.generated.resources.value_dialog_increase
import org.jetbrains.compose.resources.stringResource

/** A number within [range], stepped with its arrows or typed. */
@Composable
internal fun StepNumber(
    label: String,
    value: Double,
    range: NumberRange,
    width: Dp = FULL,
    onChange: (Double) -> Unit,
) {
    NumberField(
        value = value,
        onValueChange = onChange,
        label = label,
        range = range,
        actions = NumberFieldActions(
            increase = stringResource(Res.string.value_dialog_increase),
            decrease = stringResource(Res.string.value_dialog_decrease),
        ),
        modifier = (if (width == FULL) Modifier.fillMaxWidth() else Modifier.width(width))
            .testTag(rowActionFieldTag(label)),
    )
}

/** A time of day on the time spinner, kept as the step's `HH:mm`, on the clock [LocalTwentyFourHourClock] names. */
@Composable
internal fun StepTime(time: String, onPick: (String) -> Unit) =
    StepTime(stringResource(Res.string.action_field_time), time, onPick)

/** A time of day on the time spinner under [label], kept as `HH:mm`. */
@Composable
internal fun StepTime(label: String, time: String, onPick: (String) -> Unit) {
    val minutes = parseTimeOfDay(time)?.let { it.hour * MINUTES_PER_HOUR + it.minute } ?: 0
    TimeField(
        minutes = minutes,
        onMinutesChange = { picked ->
            onPick(String.format(Locale.ROOT, "%02d:%02d", picked / MINUTES_PER_HOUR, picked % MINUTES_PER_HOUR))
        },
        label = label,
        labels = TimeFieldLabels(
            hour = stringResource(Res.string.time_field_hour),
            minute = stringResource(Res.string.time_field_minute),
            period = stringResource(Res.string.time_field_period),
            am = stringResource(Res.string.timer_am),
            pm = stringResource(Res.string.timer_pm),
        ),
        actions = TimeFieldActions(
            now = stringResource(Res.string.time_field_now),
            done = stringResource(Res.string.preview_layout_done),
            increase = stringResource(Res.string.value_dialog_increase),
            decrease = stringResource(Res.string.value_dialog_decrease),
        ),
        use24Hour = LocalTwentyFourHourClock.current,
        modifier = Modifier.testTag(rowActionFieldTag(label)),
    )
}

private const val MINUTES_PER_HOUR = 60
