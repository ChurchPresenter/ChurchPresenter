package org.churchpresenter.app.churchpresenter

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.churchpresenter.dialogs.AddLabelDialog
import org.churchpresenter.dialogs.CrashFeedbackDialog
import org.churchpresenter.dialogs.KonamiEasterEggDialog
import org.churchpresenter.dialogs.SavePresetDialog
import org.churchpresenter.calendar.PresetStore
import org.churchpresenter.diagnostics.CrashReporter
import org.churchpresenter.settings.calendarFolder

/** The dialogs the main screen opens itself: presets, labels, and the two it offers unasked. */
@Composable
internal fun MainDesktopScope.MainDesktopDialogs() {
    val presetStore = remember(appSettings.calendarStorageDirectory) { PresetStore(appSettings.calendarFolder()) }
    // presets.json lives in the calendar folder, which may be a shared or synced drive: it is read
    // and written off the UI thread.
    val presetScope = rememberCoroutineScope()
    var existingPresetNames by remember(state.presetToSave) { mutableStateOf(emptyList<String>()) }
    LaunchedEffect(state.presetToSave) {
        if (state.presetToSave != null) {
            existingPresetNames = withContext(Dispatchers.IO) { presetStore.load().presets.map { it.name } }
        }
    }
    SavePresetDialog(
        item = state.presetToSave,
        existingNames = existingPresetNames,
        onConfirm = { name ->
            state.presetToSave?.let { item -> presetScope.launch(Dispatchers.IO) { presetStore.add(name, item) } }
        },
        onDismiss = { state.presetToSave = null },
    )

    val background = SetAsBackgroundConfirmation(state, onSettingsChange)
    SetBackgroundConfirmDialog(
        pending = state.pendingBackground,
        onConfirm = background::confirm,
        onDismiss = background::dismiss,
    )

    val editingLabelItem = state.editingLabelItem
    AddLabelDialog(
        isVisible = state.showAddLabelDialog,
        onDismiss = {
            state.showAddLabelDialog = false
            state.editingLabelItem = null
        },
        onConfirm = { text, textColor, backgroundColor ->
            val editing = state.editingLabelItem
            if (editing != null) {
                currentScheduleActions.updateLabel(editing.id, text, textColor, backgroundColor)
            } else {
                currentScheduleActions.addLabel(text, textColor, backgroundColor)
            }
            state.showAddLabelDialog = false
            state.editingLabelItem = null
        },
        existingText = editingLabelItem?.text ?: "",
        // Empty, not a hardcoded pair: a new label picks its colours up from the active theme.
        existingTextColor = editingLabelItem?.textColor.orEmpty(),
        existingBackgroundColor = editingLabelItem?.backgroundColor.orEmpty(),
        isEdit = editingLabelItem != null,
    )

    KonamiEasterEggDialog(
        isVisible = state.showKonamiEasterEgg,
        onDismiss = { state.showKonamiEasterEgg = false },
    )

    val feedbackScope = rememberCoroutineScope()
    if (state.showCrashFeedback) {
        CrashFeedbackDialog(
            onDismiss = { state.showCrashFeedback = false },
            onSend = { comment, email ->
                // Sending waits for the network (Sentry's flush), so it never runs on this thread.
                feedbackScope.launch(Dispatchers.IO) { CrashReporter.sendUserFeedback(comment, email = email) }
                state.showCrashFeedback = false
            },
        )
    }
}
