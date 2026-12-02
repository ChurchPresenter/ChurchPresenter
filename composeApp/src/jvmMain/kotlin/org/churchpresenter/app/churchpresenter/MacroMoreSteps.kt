package org.churchpresenter.app.churchpresenter

import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import org.churchpresenter.app.churchpresenter.remote.MoreSteps
import org.churchpresenter.sharedui.models.Tabs
import java.io.File

/** What the Bible, schedule and event steps ask of the root's own state. */
internal fun AppRootState.moreSteps(): MoreSteps = MoreSteps(
    bibleStep = { step ->
        // The tab is opened first: the step waits in its channel until the tab is there to take it.
        helperSelectTabFlow.tryEmit(Tabs.BIBLE)
        bibleSteps.trySend(step)
    },
    transpose = { steps ->
        val outputs = appSettings.projectionSettings.browserSourceOutputs.indices
        outputs.forEach { presenterManager.stepBrowserSourceTranspose(it, steps) }
        !outputs.isEmpty()
    },
    addToSchedule = { kind, value -> addMacroRow(kind, value) },
    loadSchedule = { path -> currentScheduleActions.openScheduleFile(path) },
    awaitEvent = { event ->
        when (event) {
            "row" -> snapshotFlow { lastLiveRowId }.drop(1).first()
            "live" -> snapshotFlow { presenterManager.liveContent.value }.drop(1).first { it.isNotEmpty() }
            else -> snapshotFlow { presenterManager.anythingLive }.first { !it }
        }
    },
)

/** Adds the row an Add to schedule step names; false when there is no such song or file. */
private suspend fun AppRootState.addMacroRow(kind: String, value: String): Boolean {
    val actions = currentScheduleActions
    return when (kind) {
        "song" -> findHelperSong(helperSongs, value)?.let { actions.addRow(it.asScheduleItem(), null) } != null
        "file" -> actions.addFiles(listOf(File(value))).isEmpty()
        "web" -> {
            actions.addWebsite(value, value)
            true
        }
        "label" -> {
            // Blank colors: a label takes its colors from the active theme, as one added by hand does.
            actions.addLabel(value, "", "")
            true
        }
        else -> false
    }
}
