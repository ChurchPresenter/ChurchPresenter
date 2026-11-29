package org.churchpresenter.app.churchpresenter

import androidx.compose.ui.Modifier
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.macros.slotKeyLabel
import org.churchpresenter.macros.MacroDeckState
import org.churchpresenter.macros.MacroDeckActions
import org.churchpresenter.macros.MacroDeckRuns
import org.churchpresenter.macros.MacroDeck
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import org.churchpresenter.macros.MacroBuilderContext
import org.churchpresenter.macros.MacroBuilderDialog
import org.churchpresenter.macros.MacroRunStatus
import org.churchpresenter.schedule.LocalActionChoices
import org.churchpresenter.settings.Macro
import org.churchpresenter.sharedui.utils.ShortcutMap
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.cancel
import org.churchpresenter.strings.generated.resources.macros_deck_ask
import org.churchpresenter.strings.generated.resources.macros_run
import org.churchpresenter.theme.components.GhostButton
import org.churchpresenter.theme.components.RaisedButton
import org.jetbrains.compose.resources.stringResource

/** What the Macros deck and the Macros button read and do, wired to the app's macro runs. */
class MacroHooks(
    val running: () -> MacroRunStatus? = { null },
    val lastRun: () -> String? = { null },
    val asking: () -> Macro? = { null },
    val onStop: () -> Unit = {},
    val onConfirm: () -> Unit = {},
    val onCancelAsk: () -> Unit = {},
    /** Opens the Macro Builder, with a new macro added when its argument is true. */
    val onOpenBuilder: (Boolean) -> Unit = {},
)

/** The hooks over [AppRootState]'s macro state. */
internal fun AppRootState.macroHooks() = MacroHooks(
    running = { macroRun },
    lastRun = { lastMacroRun },
    asking = { askingMacro },
    onStop = ::stopMacro,
    onConfirm = ::confirmMacro,
    onCancelAsk = { askingMacro = null },
    onOpenBuilder = ::openMacroBuilder,
)

/** The Macro Builder window and the MIDI & OSC dialog it opens -- dev mode only. */
@Composable
internal fun MainWindowScope.MacroWindows() = with(root) {
    if (!devMode) return@with
    val serverUrl by companionServer.serverUrl.collectAsState()
    val shortcuts = remember(appSettings.keyboardShortcutSettings) {
        ShortcutMap.from(appSettings.keyboardShortcutSettings)
    }
    CompositionLocalProvider(LocalActionChoices provides rememberActionChoices()) {
        MacroBuilderDialog(
            isVisible = showMacroBuilder,
            macros = appSettings.macros,
            context = MacroBuilderContext(
                rows = currentScheduleItems,
                shortcuts = shortcuts,
                serverUrl = serverUrl,
                running = macroRun,
                onRun = ::runMacro,
                onOpenShortcuts = { showKeyboardShortcutsDialog = true },
                onOpenControl = { showControlDialog = true },
            ),
            onSave = { macros ->
                appSettings = appSettings.copy(macros = macros)
                settingsManager.saveSettings(appSettings)
            },
            onDismiss = { showMacroBuilder = false },
            startNew = macroBuilderStartsNew,
        )
    }
    // With the deck hidden there is nowhere for Ask before running to ask, so it asks here.
    askingMacro?.takeIf { !appSettings.showMacrosDeck }?.let { macro ->
        AlertDialog(
            onDismissRequest = { askingMacro = null },
            text = { Text(stringResource(Res.string.macros_deck_ask, macro.name)) },
            confirmButton = {
                RaisedButton(onClick = ::confirmMacro) { Text(stringResource(Res.string.macros_run)) }
            },
            dismissButton = {
                GhostButton(onClick = { askingMacro = null }) { Text(stringResource(Res.string.cancel)) }
            },
        )
    }
    ControlSetup(showControlDialog, controlHub, appSettings, currentScheduleItems, { change ->
        appSettings = change(appSettings)
        settingsManager.saveSettings(appSettings)
    }) { showControlDialog = false }
}

/**
 * Runs [macro]'s actions -- or, when it asks first, holds it for the operator to confirm. Pressing it
 * again while it is still going starts it over, unless it runs only once at a time.
 */
internal fun AppRootState.runMacro(macro: Macro) {
    if (!devMode) return
    if (macro.askBeforeRun) askingMacro = macro else startMacro(macro)
}

/** Runs the macro held by Ask before running. */
internal fun AppRootState.confirmMacro() {
    val macro = askingMacro ?: return
    askingMacro = null
    startMacro(macro)
}

private fun AppRootState.startMacro(macro: Macro) {
    val key = macroRunKey(macro.id)
    if (macro.runOnce && showRunner.isRunning(key)) return
    val steps = macro.actions.size
    macroRun = MacroRunStatus(macro.id, 0, steps)
    val job = showRunner.run(macro.actions, key) { step -> macroRun = MacroRunStatus(macro.id, step, steps) }
    job.invokeOnCompletion {
        if (macroRun?.macroId == macro.id) {
            macroRun = null
            lastMacroRun = macro.name
        }
    }
}

/** Stops the macro running now, its waits included. */
internal fun AppRootState.stopMacro() {
    macroRun?.let { showRunner.cancel(macroRunKey(it.macroId)) }
    askingMacro = null
}

/** Opens the Macro Builder: on the macros as they are, or with a new one added when [startNew]. */
internal fun AppRootState.openMacroBuilder(startNew: Boolean) {
    if (!devMode) return
    macroBuilderStartsNew = startNew
    showMacroBuilder = true
}

private fun macroRunKey(id: String) = "macro:$id"

/**
 * The Macros deck under the live preview (dev mode only, and only once Settings → System shows it):
 * a key per macro, what is running, Stop, and the macro waiting for Ask before running.
 */
@Composable
internal fun SidebarMacroDeck(
    appSettings: AppSettings,
    showControl: SidebarShowControl,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hooks = showControl.macros
    val shortcuts = remember(appSettings.keyboardShortcutSettings) {
        ShortcutMap.from(appSettings.keyboardShortcutSettings)
    }
    val keyLabels = appSettings.macros.associate { it.id to slotKeyLabel(shortcuts, it.keySlot) }
    MacroDeck(
        state = MacroDeckState(
            macros = appSettings.macros,
            runs = MacroDeckRuns(hooks.running(), hooks.lastRun(), hooks.asking()),
            expanded = appSettings.macrosDeckExpanded,
            rows = showControl.rows,
            keyLabels = keyLabels,
        ),
        actions = MacroDeckActions(
            onRun = showControl.onRunMacro,
            onStop = hooks.onStop,
            onConfirm = hooks.onConfirm,
            onCancelAsk = hooks.onCancelAsk,
            onExpandedChange = { open -> onSettingsChange { it.copy(macrosDeckExpanded = open) } },
            onOpenBuilder = hooks.onOpenBuilder,
        ),
        modifier = modifier,
    )
}
