package org.churchpresenter.app.churchpresenter

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.surface.AlertDialog
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.macros.MacroBuilderContext
import org.churchpresenter.macros.MacroBuilderDialog
import org.churchpresenter.macros.MacroDeckActions
import org.churchpresenter.macros.MacroDeckRuns
import org.churchpresenter.macros.MacroDeckState
import org.churchpresenter.macros.MacroRunStatus
import org.churchpresenter.macros.MacroStrip
import org.churchpresenter.macros.slotKeyLabel
import org.churchpresenter.schedule.LocalActionChoices
import org.churchpresenter.schedule.LocalShowControlDevMode
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.Macro
import org.churchpresenter.sharedui.utils.ShortcutMap
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.cancel
import org.churchpresenter.strings.generated.resources.macros_deck_ask
import org.churchpresenter.strings.generated.resources.macros_run
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.theme.spacing04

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
    /** What a Wait for operator step shows while it waits, or null. */
    val waiting: () -> String? = { null },
    /** A note a running macro is showing the operator, or null. */
    val note: () -> String? = { null },
    /** Lets a Wait for operator step run on. */
    val onContinue: () -> Unit = {},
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
    waiting = { macroWaitingFor },
    note = { macroNote },
    onContinue = ::continueMacro,
)

/** The Macro Builder window, and Ask before running's question when the deck is hidden. */
@Composable
internal fun MainWindowScope.MacroWindows() = with(root) {
    val serverUrl by companionServer.serverUrl.collectAsState()
    val shortcuts = remember(appSettings.keyboardShortcutSettings) {
        ShortcutMap.from(appSettings.keyboardShortcutSettings)
    }
    CompositionLocalProvider(
        LocalActionChoices provides rememberActionChoices(),
        LocalShowControlDevMode provides devMode,
    ) {
        MacroBuilderDialog(
            isVisible = showMacroBuilder,
            macros = appSettings.macros,
            context = MacroBuilderContext(
                rows = currentScheduleItems,
                shortcuts = shortcuts,
                serverUrl = serverUrl,
                running = macroRun,
                onRun = ::runMacro,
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
                StandardButton(
                    text = stringResource(Res.string.macros_run),
                    onClick = ::confirmMacro,
                    hierarchy = ButtonHierarchy.Primary,
                )
            },
            dismissButton = {
                StandardButton(
                    text = stringResource(Res.string.cancel),
                    onClick = { askingMacro = null },
                    hierarchy = ButtonHierarchy.Tertiary,
                )
            },
        )
    }
}

/**
 * Runs [macro]'s actions -- or, when it asks first, holds it for the operator to confirm. Pressing it
 * again while it is still going starts it over, unless it runs only once at a time.
 */
internal fun AppRootState.runMacro(macro: Macro) {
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
            macroNote = null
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
    macroBuilderStartsNew = startNew
    showMacroBuilder = true
}

private fun macroRunKey(id: String) = "macro:$id"

/**
 * The Macros strip along the bottom of the main screen, once Settings → System shows it: a key per
 * macro, what is running, Stop, and the macro waiting for Ask before running.
 */
@Composable
internal fun MacroStripPane(appSettings: AppSettings, showControl: SidebarShowControl) {
    val hooks = showControl.macros
    val shortcuts = remember(appSettings.keyboardShortcutSettings) {
        ShortcutMap.from(appSettings.keyboardShortcutSettings)
    }
    val keyLabels = appSettings.macros.associate { it.id to slotKeyLabel(shortcuts, it.keySlot) }
    MacroStrip(
        state = MacroDeckState(
            macros = appSettings.macros,
            runs = MacroDeckRuns(hooks.running(), hooks.lastRun(), hooks.asking(), hooks.waiting(), hooks.note()),
            rows = showControl.rows,
            keyLabels = keyLabels,
        ),
        actions = MacroDeckActions(
            onRun = showControl.onRunMacro,
            onStop = hooks.onStop,
            onConfirm = hooks.onConfirm,
            onCancelAsk = hooks.onCancelAsk,
            onOpenBuilder = hooks.onOpenBuilder,
            onContinue = hooks.onContinue,
        ),
        // 4dp over the tab's own 4dp below its panels: the 8dp its panels keep between them.
        modifier = Modifier.padding(start = spacing04, end = spacing04, top = spacing04),
    )
}
