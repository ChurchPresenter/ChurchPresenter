package org.churchpresenter.app.churchpresenter

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.churchpresenter.calendar.PresetStore
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.diagnostics.CrashReporter
import org.churchpresenter.diagnostics.Log
import org.churchpresenter.dialogs.AddLabelDialog
import org.churchpresenter.dialogs.CrashFeedbackDialog
import org.churchpresenter.dialogs.KonamiEasterEggDialog
import org.churchpresenter.dialogs.SavePresetDialog
import org.churchpresenter.settings.calendarFolder
import org.churchpresenter.settings.calendarFolderShown
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.preset_save_failed
import org.jetbrains.compose.resources.stringResource
import java.io.IOException

/** The dialogs the main screen opens itself: presets, labels, and the two it offers unasked. */
@Composable
internal fun MainDesktopScope.MainDesktopDialogs() {
    val presetScope = rememberCoroutineScope()
    val presets = remember(appSettings.calendarStorageDirectory) {
        PresetSaving(PresetStore(appSettings.calendarFolder()), presetScope)
    }
    LaunchedEffect(state.presetToSave, presets) { if (state.presetToSave != null) presets.open() }
    val saveFailedText = stringResource(Res.string.preset_save_failed, appSettings.calendarFolderShown().path)
    SavePresetDialog(
        item = state.presetToSave,
        existingNames = presets.existingNames,
        onConfirm = { name ->
            state.presetToSave?.let { item ->
                presets.save(name, item) { if (state.presetToSave === item) state.presetToSave = null }
            }
        },
        onDismiss = { state.presetToSave = null },
        error = saveFailedText.takeIf { presets.failed },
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

/**
 * The Save preset dialog's reads and writes. presets.json lives in the calendar folder, which may be a
 * shared or synced drive: it is read and written off the UI thread, and a write it refuses leaves the
 * dialog open with the reason.
 */
private class PresetSaving(private val store: PresetStore, private val scope: CoroutineScope) {
    var existingNames by mutableStateOf(emptyList<String>())
        private set
    var failed by mutableStateOf(false)
        private set
    private var saving = false

    /** Readies the dialog for another item. */
    suspend fun open() {
        failed = false
        existingNames = emptyList()
        existingNames = withContext(Dispatchers.IO) { store.load().presets.map { it.name } }
    }

    fun save(name: String, item: ScheduleItem, onSaved: () -> Unit) {
        if (saving) return
        saving = true
        scope.launch {
            val saved = withContext(Dispatchers.IO) { write(name, item) }
            saving = false
            failed = !saved
            if (saved) onSaved()
        }
    }

    private fun write(name: String, item: ScheduleItem): Boolean = try {
        store.add(name, item)
        true
    } catch (e: IOException) {
        Log.warn("presets", "Could not save the preset: ${e.message}")
        false
    }
}
