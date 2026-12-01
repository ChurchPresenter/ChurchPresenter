package org.churchpresenter.app.churchpresenter

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.schedule.ScheduleProgress
import org.churchpresenter.schedule.rowTimes
import org.churchpresenter.schedule.trackProgress
import org.churchpresenter.server.ScheduleViewEntry
import org.churchpresenter.server.ScheduleViewState

/** How long the outputs must hold still before progress moves: a change sets mode and content apart. */
private const val SETTLE_MS = 500L

/** Everything that can move the service on. */
private data class ProgressInputs(
    val onAir: OnAirState,
    val rows: List<ScheduleItem>,
    val liveRowId: String?,
    val selectedId: String?,
    val progress: ScheduleProgress,
)

/**
 * Follows the outputs to mark Schedule rows live and done, and publishes the result for the
 * schedule view page. Here rather than in the Schedule tab, which is not composed while its panel
 * is closed.
 */
@Composable
internal fun MainDesktopScope.ScheduleProgressEffects() {
    LaunchedEffect(scheduleViewModel, presenterManager) {
        snapshotFlow {
            ProgressInputs(
                onAir = presenterManager.onAirState(),
                rows = scheduleViewModel.scheduleItems.toList(),
                liveRowId = scheduleViewModel.liveRowId,
                selectedId = scheduleViewModel.selectedItemId,
                progress = scheduleViewModel.progress,
            )
        }.distinctUntilChanged().collectLatest { inputs ->
            delay(SETTLE_MS)
            scheduleViewModel.trackProgress(
                isOnAir = { scheduleRowTakesAir(it, inputs.onAir, inputs.liveRowId) },
                isStillOn = { scheduleRowStillOnAir(it, inputs.onAir) },
            )
        }
    }
    LaunchedEffect(scheduleViewModel, publish.onScheduleViewChanged) {
        snapshotFlow { scheduleViewEntries() }
            .distinctUntilChanged()
            .collect { publish.onScheduleViewChanged?.invoke(it) }
    }
}

private fun MainDesktopScope.scheduleViewEntries(): List<ScheduleViewEntry> {
    val times = scheduleViewModel.rowTimes()
    val progress = scheduleViewModel.progress
    return scheduleViewModel.scheduleItems.map { item ->
        ScheduleViewEntry(
            item = item,
            time = times[item.id]?.text,
            timeEstimated = times[item.id]?.estimated == true,
            state = when (item.id) {
                in progress.liveIds -> ScheduleViewState.LIVE
                in progress.doneIds -> ScheduleViewState.DONE
                else -> ScheduleViewState.UPCOMING
            },
        )
    }
}
