package org.churchpresenter.announcements

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tv
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import org.churchpresenter.core.models.schedule.formatTimer
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_pause
import org.churchpresenter.icons.generated.resources.ic_play
import org.churchpresenter.icons.generated.resources.ic_playlist_add
import org.churchpresenter.icons.generated.resources.ic_refresh
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.composables.DropdownSettingsField
import org.churchpresenter.sharedui.composables.tabMovesFocus
import org.churchpresenter.sharedui.guide.GuideTargets
import org.churchpresenter.sharedui.guide.guideTarget
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.canvas_source_clock
import org.churchpresenter.strings.generated.resources.timer_am
import org.churchpresenter.strings.generated.resources.timer_clock_format
import org.churchpresenter.strings.generated.resources.timer_clock_format_12h
import org.churchpresenter.strings.generated.resources.timer_clock_format_12h_sec
import org.churchpresenter.strings.generated.resources.timer_clock_format_24h
import org.churchpresenter.strings.generated.resources.timer_clock_format_24h_sec
import org.churchpresenter.strings.generated.resources.timer_expired_text_hint
import org.churchpresenter.strings.generated.resources.timer_expired_text_label
import org.churchpresenter.strings.generated.resources.timer_mode_clock
import org.churchpresenter.strings.generated.resources.timer_mode_duration
import org.churchpresenter.strings.generated.resources.timer_pm
import org.churchpresenter.strings.generated.resources.timer_target_time
import org.churchpresenter.strings.generated.resources.timer_title
import org.churchpresenter.strings.generated.resources.tooltip_add_to_schedule
import org.churchpresenter.strings.generated.resources.tooltip_go_live
import org.churchpresenter.strings.generated.resources.tooltip_hide_from_stage_monitor
import org.churchpresenter.strings.generated.resources.tooltip_send_to_stage_monitor
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing12
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes

/* The Announcements tab's timer: its mode, its display, its steppers, its controls. */

@Composable
internal fun AnnouncementsTabScope.AnnouncementsTimerSection(viewModel: AnnouncementsViewModel) {
    // ── TIMER section ──────────────────────────────────────
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing12),
    ) {
        val timerLabel = stringResource(Res.string.timer_title)
        val timerModeDurationLabel = stringResource(Res.string.timer_mode_duration)
        val timerModeClockLabel = stringResource(Res.string.timer_mode_clock)
        val timerModeClockDisplayLabel = stringResource(Res.string.canvas_source_clock)
        val timerTargetTimeLabel = stringResource(Res.string.timer_target_time)
        // Not `remember`ed: re-checked every recomposition so a live OS format change
        // (12h <-> 24h) takes effect immediately without requiring an app restart.
        val use24Hour = use24HourClock
        val targetIsPm = viewModel.targetHour >= 12
        fun displayHour(hour24: Int): Int =
            if (use24Hour) hour24 else ((hour24 + ANNOUNCEMENT_HOUR_WRAP_OFFSET) % ANNOUNCEMENT_HOURS_PER_HALF_DAY) + 1

        TimerModeTrack(
            modes = listOf(
                Constants.TIMER_MODE_DURATION to timerLabel,
                Constants.TIMER_MODE_COUNT_UP to timerModeDurationLabel,
                Constants.TIMER_MODE_CLOCK to timerModeClockLabel,
                Constants.TIMER_MODE_CLOCK_DISPLAY to timerModeClockDisplayLabel,
            ),
            selected = viewModel.timerMode,
            onSelect = { mode ->
                // Switching modes makes whatever was ticking on output stale
                // (it's counting down/up for a mode that's no longer selected) — stop it,
                // and release live status so the new mode starts as preview-only again.
                output?.pauseAnnouncementTimer(0)
                output?.setAnnouncementTickerLive(false)
                viewModel.timerMode = mode
                viewModel.saveToSettings(onSettingsChange)
            },
        )

        // Countdown / count-up / live clock display
        Text(
            text = when {
                viewModel.isTimerExpired -> viewModel.timerExpiredText.ifBlank { timerExpiredLabel }
                viewModel.timerMode == Constants.TIMER_MODE_CLOCK_DISPLAY ->
                    viewModel.liveClockText
                else -> formatTimer(viewModel.timerDisplayValue)
            },
            style = AppTheme.typography.readout,
            color = if (viewModel.isTimerExpired) {
                AppTheme.colors.error
            } else {
                AppTheme.colors.onSurfaceVariant
            },
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )

        // The target only means something in Specific Time; the other modes give it no space.
        if (viewModel.timerMode == Constants.TIMER_MODE_CLOCK) {
            val amPm = stringResource(if (targetIsPm) Res.string.timer_pm else Res.string.timer_am)
            val amPmSuffix = if (use24Hour) "" else " $amPm"
            Text(
                text = "$timerTargetTimeLabel %02d:%02d:%02d%s".format(
                    displayHour(viewModel.targetHour),
                    viewModel.targetMinute,
                    viewModel.targetSecond,
                    amPmSuffix,
                ),
                style = AppTheme.typography.captionSemiBold,
                color = AppTheme.colors.primary,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
        }

        // Steppers
        val sepColor = AppTheme.colors.onSurfaceVariant.copy(alpha = 0.4f)
        val sepStyle = AppTheme.typography.headline
        // separator aligns with the center of the number well (after the + key and its gap)
        val sepBox: @Composable () -> Unit = {
            Box(
                modifier = Modifier
                    .padding(top = ANNOUNCEMENT_STEP_KEY_HEIGHT + ANNOUNCEMENT_STEP_GAP)
                    .height(ANNOUNCEMENT_WELL_HEIGHT),
                contentAlignment = Alignment.Center,
            ) {
                Text(":", style = sepStyle, color = sepColor)
            }
        }
        if (viewModel.timerMode == Constants.TIMER_MODE_DURATION) {
            DurationSteppers(viewModel, sepBox)
        } else if (viewModel.timerMode == Constants.TIMER_MODE_CLOCK) {
            ClockSteppers(viewModel, use24Hour, targetIsPm, ::displayHour, sepBox)
        } else if (viewModel.timerMode == Constants.TIMER_MODE_CLOCK_DISPLAY) {
            ClockFormatField(viewModel)
        }

        TimerControls(viewModel)
        ExpiredTextField(viewModel)
    }
}

@Composable
private fun AnnouncementsTabScope.DurationSteppers(viewModel: AnnouncementsViewModel, sepBox: @Composable () -> Unit) {
    var hrText by remember { mutableStateOf("%02d".format(viewModel.timerHours)) }
    var minText by remember { mutableStateOf("%02d".format(viewModel.timerMinutes)) }
    var secText by remember { mutableStateOf("%02d".format(viewModel.timerSeconds)) }
    LaunchedEffect(viewModel.timerHours) {
        hrText = "%02d".format(viewModel.timerHours)
    }
    LaunchedEffect(viewModel.timerMinutes) {
        minText = "%02d".format(viewModel.timerMinutes)
    }
    LaunchedEffect(viewModel.timerSeconds) {
        secText = "%02d".format(viewModel.timerSeconds)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement =
        Arrangement.spacedBy(spacing02, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.Top,
    ) {
        TimerColumn(
            hrText,
            hrLabel,
            onIncrement = {
                viewModel.stepTimerHours(1)
                viewModel.saveToSettings(onSettingsChange)
            },
            onDecrement = {
                viewModel.stepTimerHours(-1)
                viewModel.saveToSettings(onSettingsChange)
            },
            onValueChange = { v ->
                val d = v.filter { it.isDigit() }.take(2)
                hrText = d
                d.toIntOrNull()?.let {
                    viewModel.timerHours = it
                    viewModel.saveToSettings(onSettingsChange)
                }
            },
        )
        sepBox()
        TimerColumn(
            minText,
            minLabel,
            onIncrement = {
                viewModel.stepTimerMinutes(1)
                viewModel.saveToSettings(onSettingsChange)
            },
            onDecrement = {
                viewModel.stepTimerMinutes(-1)
                viewModel.saveToSettings(onSettingsChange)
            },
            onValueChange = { v ->
                val d = v.filter { it.isDigit() }.take(2)
                minText = d
                d.toIntOrNull()?.let {
                    viewModel.timerMinutes = it
                    viewModel.saveToSettings(onSettingsChange)
                }
            },
        )
        sepBox()
        TimerColumn(
            secText,
            secLabel,
            onIncrement = {
                viewModel.stepTimerSeconds(1)
                viewModel.saveToSettings(onSettingsChange)
            },
            onDecrement = {
                viewModel.stepTimerSeconds(-1)
                viewModel.saveToSettings(onSettingsChange)
            },
            onValueChange = { v ->
                val d = v.filter { it.isDigit() }.take(2)
                secText = d
                d.toIntOrNull()?.let {
                    viewModel.timerSeconds = it.coerceIn(0, ANNOUNCEMENT_MAX_SECOND)
                    viewModel.saveToSettings(onSettingsChange)
                }
            },
        )
    }
}

@Composable
private fun AnnouncementsTabScope.ClockSteppers(
    viewModel: AnnouncementsViewModel,
    use24Hour: Boolean,
    targetIsPm: Boolean,
    displayHour: (Int) -> Int,
    sepBox: @Composable () -> Unit,
) {
    var tHrText by remember {
        mutableStateOf("%02d".format(displayHour(viewModel.targetHour)))
    }
    var tMinText by remember { mutableStateOf("%02d".format(viewModel.targetMinute)) }
    var tSecText by remember { mutableStateOf("%02d".format(viewModel.targetSecond)) }
    LaunchedEffect(viewModel.targetHour) {
        tHrText = "%02d".format(displayHour(viewModel.targetHour))
    }
    LaunchedEffect(viewModel.targetMinute) {
        tMinText = "%02d".format(viewModel.targetMinute)
    }
    LaunchedEffect(viewModel.targetSecond) {
        tSecText = "%02d".format(viewModel.targetSecond)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement =
        Arrangement.spacedBy(spacing02, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.Top,
    ) {
        TimerColumn(
            tHrText,
            hrLabel,
            onIncrement = {
                viewModel.stepTargetHour(1)
                viewModel.saveToSettings(onSettingsChange)
            },
            onDecrement = {
                viewModel.stepTargetHour(-1)
                viewModel.saveToSettings(onSettingsChange)
            },
            onValueChange = { v ->
                val d = v.filter { it.isDigit() }.take(2)
                tHrText = d
                d.toIntOrNull()?.let { entered ->
                    viewModel.targetHour = enteredHour24(entered, use24Hour, targetIsPm)
                    viewModel.saveToSettings(onSettingsChange)
                }
            },
        )
        sepBox()
        TimerColumn(
            tMinText,
            minLabel,
            onIncrement = {
                viewModel.stepTargetMinute(1)
                viewModel.saveToSettings(onSettingsChange)
            },
            onDecrement = {
                viewModel.stepTargetMinute(-1)
                viewModel.saveToSettings(onSettingsChange)
            },
            onValueChange = { v ->
                val d = v.filter { it.isDigit() }.take(2)
                tMinText = d
                d.toIntOrNull()?.let {
                    viewModel.targetMinute = it
                    viewModel.saveToSettings(onSettingsChange)
                }
            },
        )
        sepBox()
        TimerColumn(
            tSecText,
            secLabel,
            onIncrement = {
                viewModel.stepTargetSecond(1)
                viewModel.saveToSettings(onSettingsChange)
            },
            onDecrement = {
                viewModel.stepTargetSecond(-1)
                viewModel.saveToSettings(onSettingsChange)
            },
            onValueChange = { v ->
                val d = v.filter { it.isDigit() }.take(2)
                tSecText = d
                d.toIntOrNull()?.let {
                    viewModel.targetSecond = it.coerceIn(0, ANNOUNCEMENT_MAX_SECOND)
                    viewModel.saveToSettings(onSettingsChange)
                }
            },
        )
        if (!use24Hour) {
            sepBox()
            AmPmToggle(
                isPm = targetIsPm,
                onToggle = {
                    viewModel.targetHour =
                        (viewModel.targetHour + ANNOUNCEMENT_HOURS_PER_HALF_DAY) % ANNOUNCEMENT_HOURS_PER_DAY
                    viewModel.saveToSettings(onSettingsChange)
                },
            )
        }
    }
}

@Composable
private fun AnnouncementsTabScope.ClockFormatField(viewModel: AnnouncementsViewModel) {
    val clockFormatLabels = mapOf(
        "h:mm:ss a" to stringResource(Res.string.timer_clock_format_12h_sec),
        "h:mm a" to stringResource(Res.string.timer_clock_format_12h),
        "HH:mm:ss" to stringResource(Res.string.timer_clock_format_24h_sec),
        "HH:mm" to stringResource(Res.string.timer_clock_format_24h),
    )
    val patternForLabel = clockFormatLabels.entries.associate { (pattern, label) -> label to pattern }
    DropdownSettingsField(
        value = clockFormatLabels[viewModel.liveClockFormat]
            ?: viewModel.liveClockFormat,
        options = clockFormatLabels.values.toList(),
        onValueChange = { picked ->
            patternForLabel[picked]?.let {
                viewModel.liveClockFormat = it
                viewModel.saveToSettings(onSettingsChange)
            }
        },
        label = stringResource(Res.string.timer_clock_format),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Play/pause, reset, stage monitor, Save preset, Add to schedule and Go live, for the timer. */
@Composable
private fun AnnouncementsTabScope.TimerControls(viewModel: AnnouncementsViewModel) {
    // Controls row
    @OptIn(ExperimentalLayoutApi::class)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing06, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(spacing08),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        val total = viewModel.timerHours * 3600 + viewModel.timerMinutes * 60 + viewModel.timerSeconds
        // All four modes now have a real play/pause concept — pressing it on one
        // stops any other timer/clock ticker AND the announcement text (mutually
        // exclusive, see isTimerRunning/announcementTextIsLive above) since they
        // all share the same announcementText slot.
        Tooltip(text = if (isTimerRunning) pauseLabel else startLabel) {
            IconButton(
                icon = painterResource(if (isTimerRunning) IconRes.drawable.ic_pause else IconRes.drawable.ic_play),
                contentDescription = if (isTimerRunning) pauseLabel else startLabel,
                onClick = {
                    viewModel.saveToSettings(onSettingsChange)
                    viewModel.startPauseTimer(output)
                },
                enabled = viewModel.timerMode != Constants.TIMER_MODE_DURATION || total > 0 || isTimerRunning,
                hierarchy = if (isTimerRunning) ButtonHierarchy.Secondary else ButtonHierarchy.Primary,
                intent = if (isTimerRunning) ButtonIntent.Neutral else ButtonIntent.Default,
            )
        }
        // Reset only makes sense for Timer/Duration, which count down/up from a
        // starting point. Specific Time and the live Clock always track the wall
        // clock automatically — there's nothing to reset back to.
        if (viewModel.isDurationOrCountUp) {
            Tooltip(text = resetLabel) {
                IconButton(
                    icon = painterResource(IconRes.drawable.ic_refresh),
                    contentDescription = resetLabel,
                    onClick = { viewModel.resetTimer(output) },
                    intent = ButtonIntent.Neutral,
                )
            }
        }
        // Stage Monitor already shows its own always-on clock, so the plain
        // "Clock" timer mode has nothing extra to send there.
        TimerStageMonitorButton(viewModel)
        TimerScheduleButtons(viewModel)
    }
}

/** Sends the timer to the stage monitor, or takes it off; the only other way (with Go live) to mark it live. */
@Composable
private fun AnnouncementsTabScope.TimerStageMonitorButton(viewModel: AnnouncementsViewModel) {
    if (output != null &&
        canSendToStageMonitor &&
        viewModel.timerMode != Constants.TIMER_MODE_CLOCK_DISPLAY
    ) {
        StageMonitorToggle(
            sent = isSentToStageMonitor,
            label = stringResource(
                if (isSentToStageMonitor) {
                    Res.string.tooltip_hide_from_stage_monitor
                } else {
                    Res.string.tooltip_send_to_stage_monitor
                },
            ),
            modifier = Modifier.guideTarget(GuideTargets.TIMER_TO_STAGE),
            onToggle = {
                // Sending is the only thing (besides Go Live) allowed to mark the
                // ticker live — the play/pause button above stays preview-only.
                if (!isSentToStageMonitor) {
                    // Sending Specific Time to Stage Monitor also (re)starts its
                    // ticker if it wasn't already running via the play/pause button.
                    if (viewModel.timerMode == Constants.TIMER_MODE_CLOCK) {
                        output.startAnnouncementSpecificTime(
                            viewModel.targetHour,
                            viewModel.targetMinute,
                            viewModel.targetSecond,
                        )
                    }
                    output.setAnnouncementTickerLive(true)
                }
                val liveText = formatTimer(viewModel.timerDisplayValue)
                toggleStageMonitor(viewModel, liveText)
            },
        )
    }
}

/** Save preset, Add to schedule and Go live, for the timer. */
@Composable
private fun AnnouncementsTabScope.TimerScheduleButtons(viewModel: AnnouncementsViewModel) {
    if (onSavePreset != null) {
        SavePresetIconButton(
            onClick = { onSavePreset.invoke(viewModel.buildSettings()) },
            enabled = viewModel.text.isNotBlank() ||
                viewModel.timerMode != Constants.TIMER_MODE_DURATION ||
                viewModel.timerHours > 0 ||
                viewModel.timerMinutes > 0 ||
                viewModel.timerSeconds > 0,
        )
    }
    if (onAddToSchedule != null) {
        Tooltip(text = stringResource(Res.string.tooltip_add_to_schedule)) {
            IconButton(
                icon = painterResource(IconRes.drawable.ic_playlist_add),
                contentDescription = stringResource(Res.string.tooltip_add_to_schedule),
                onClick = { onAddToSchedule.invoke(viewModel.buildSettings()) },
                hierarchy = ButtonHierarchy.Primary,
                intent = ButtonIntent.Neutral,
                enabled = viewModel.text.isNotBlank() ||
                    viewModel.timerMode != Constants.TIMER_MODE_DURATION ||
                    viewModel.timerHours > 0 ||
                    viewModel.timerMinutes > 0 ||
                    viewModel.timerSeconds > 0,
            )
        }
    }
    if (output != null) {
        Tooltip(text = stringResource(Res.string.tooltip_go_live)) {
            IconButton(
                icon = Icons.Default.Tv,
                contentDescription = stringResource(Res.string.tooltip_go_live),
                hierarchy = ButtonHierarchy.Primary,
                modifier = Modifier.guideTarget(GuideTargets.TIMER_GO_LIVE),
                onClick = {
                    // Also (re)starts Specific Time / Clock Display's ticker if it
                    // wasn't already running via the play/pause button above. Go Live
                    // is one of only two places (with Send to Stage Monitor) allowed
                    // to mark the ticker live — the play/pause button stays preview-only.
                    when (viewModel.timerMode) {
                        Constants.TIMER_MODE_CLOCK -> output.startAnnouncementSpecificTime(
                            viewModel.targetHour,
                            viewModel.targetMinute,
                            viewModel.targetSecond,
                        )
                        Constants.TIMER_MODE_CLOCK_DISPLAY -> output.startAnnouncementClockDisplay(
                            viewModel.liveClockFormat,
                        )
                        else -> {}
                    }
                    output.setAnnouncementTickerLive(true)
                    val liveText = if (viewModel.timerMode == Constants.TIMER_MODE_CLOCK_DISPLAY) {
                        viewModel.liveClockText
                    } else {
                        formatTimer(viewModel.timerDisplayValue)
                    }
                    output.setAnnouncementText(liveText)
                    output.setPresentingMode(Presenting.ANNOUNCEMENTS)
                },
            )
        }
    }
}

@Composable
private fun AnnouncementsTabScope.ExpiredTextField(viewModel: AnnouncementsViewModel) {
    // Expired text field — only meaningful for modes that actually reach an
    // endpoint (Timer countdown, Specific Time). Duration (count-up) and the
    // live Clock display never "expire".
    if (viewModel.timerMode == Constants.TIMER_MODE_DURATION || viewModel.timerMode == Constants.TIMER_MODE_CLOCK) {
        SectionLabel(stringResource(Res.string.timer_expired_text_label))
        TextField(
            value = viewModel.timerExpiredText,
            onValueChange = {
                viewModel.timerExpiredText = it
                viewModel.saveToSettings(onSettingsChange)
            },
            modifier = Modifier.fillMaxWidth().tabMovesFocus(),
            placeholder = stringResource(Res.string.timer_expired_text_hint),
            multiline = true,
        )
    }
}

/**
 * The 0-23 hour a typed hour means: itself on a 24-hour clock; on a 12-hour one, 1-12 in the half
 * of the day [isPm] says, with 12 AM midnight and 12 PM noon.
 */
internal fun enteredHour24(entered: Int, use24Hour: Boolean, isPm: Boolean): Int {
    if (use24Hour) return entered
    val clamped = entered.coerceIn(1, ANNOUNCEMENT_HOURS_PER_HALF_DAY)
    val hourInHalf = clamped % ANNOUNCEMENT_HOURS_PER_HALF_DAY
    return if (isPm) hourInHalf + ANNOUNCEMENT_HOURS_PER_HALF_DAY else hourInHalf
}
