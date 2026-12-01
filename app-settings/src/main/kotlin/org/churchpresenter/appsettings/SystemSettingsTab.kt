package org.churchpresenter.appsettings

import org.churchpresenter.settings.isWickAvailable
import androidx.compose.material3.TextButton
import org.churchpresenter.strings.generated.resources.macros_deck_show
import org.churchpresenter.strings.generated.resources.macros_deck_show_hint
import org.churchpresenter.strings.generated.resources.settings_helper_title
import org.churchpresenter.strings.generated.resources.settings_helper_tips
import org.churchpresenter.strings.generated.resources.settings_helper_show
import org.churchpresenter.strings.generated.resources.settings_helper_reset
import org.churchpresenter.settings.resettingSuggestions
import org.churchpresenter.settings.HelperSettings
import androidx.compose.ui.platform.testTag
import org.churchpresenter.strings.generated.resources.dev_mode_only_hint
import org.churchpresenter.strings.generated.resources.dev_mode_only
import org.churchpresenter.strings.generated.resources.preview_mode_hint
import org.churchpresenter.strings.generated.resources.output_guard
import org.churchpresenter.strings.generated.resources.output_guard_hint
import org.churchpresenter.strings.generated.resources.output_guard_on_hang
import org.churchpresenter.strings.generated.resources.output_guard_on_hang_hint
import org.churchpresenter.strings.generated.resources.preview_mode
import org.churchpresenter.liveoutput.withPreviewMode
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.material3.minimumInteractiveComponentSize
import org.churchpresenter.strings.generated.resources.cancel
import org.churchpresenter.strings.generated.resources.export_settings_no_passwords
import org.churchpresenter.strings.generated.resources.import_settings_keep_secrets
import org.churchpresenter.strings.generated.resources.import_settings_secrets
import org.churchpresenter.strings.generated.resources.import_settings_use_file_secrets
import org.churchpresenter.strings.generated.resources.settings_exported_no_passwords
import org.churchpresenter.theme.components.toggleRow
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import org.churchpresenter.theme.AppShape
import androidx.compose.foundation.verticalScroll
import org.churchpresenter.theme.components.RaisedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import org.churchpresenter.theme.components.KeyButton
import org.churchpresenter.theme.components.RaisedSwitch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.analytics_reporting
import org.churchpresenter.strings.generated.resources.analytics_reporting_hint
import org.churchpresenter.strings.generated.resources.clear_lottie_cache_confirm
import org.churchpresenter.strings.generated.resources.clear_remote_uploads
import org.churchpresenter.strings.generated.resources.clear_remote_uploads_confirm
import org.churchpresenter.strings.generated.resources.export_settings
import org.churchpresenter.strings.generated.resources.general
import org.churchpresenter.strings.generated.resources.import_settings
import org.churchpresenter.strings.generated.resources.import_settings_confirm
import org.churchpresenter.strings.generated.resources.launch_on_login
import org.churchpresenter.strings.generated.resources.launch_on_login_failed
import org.churchpresenter.strings.generated.resources.launch_on_login_refused
import org.churchpresenter.strings.generated.resources.remote_uploads_cleared
import org.churchpresenter.strings.generated.resources.reset_settings
import org.churchpresenter.strings.generated.resources.reset_settings_confirm
import org.churchpresenter.strings.generated.resources.send_test_event
import org.churchpresenter.strings.generated.resources.settings_export_failed
import org.churchpresenter.strings.generated.resources.settings_exported
import org.churchpresenter.strings.generated.resources.settings_import_failed
import org.churchpresenter.strings.generated.resources.start_outputs_hidden
import org.churchpresenter.strings.generated.resources.start_outputs_hidden_hint
import org.churchpresenter.strings.generated.resources.hide_cursor_on_outputs
import org.churchpresenter.strings.generated.resources.focus_search_on_tab_open
import org.churchpresenter.strings.generated.resources.focus_search_on_tab_open_hint
import org.churchpresenter.strings.generated.resources.hide_cursor_on_outputs_hint
import org.churchpresenter.strings.generated.resources.overlay_end_clears_display
import org.churchpresenter.strings.generated.resources.overlay_end_clears_display_hint
import org.churchpresenter.strings.generated.resources.system_manage_settings
import org.churchpresenter.strings.generated.resources.test_event_dev_only
import org.churchpresenter.strings.generated.resources.test_event_failed
import org.churchpresenter.strings.generated.resources.test_event_sent
import org.churchpresenter.strings.generated.resources.test_event_title
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.churchpresenter.sharedui.composables.SettingsScrollbar
import org.churchpresenter.sharedui.composables.SettingsScrollbarGutter
import org.churchpresenter.server.CompanionServer
import org.churchpresenter.profiles.FileManager
import org.churchpresenter.diagnostics.CrashReporter
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.ProjectionSettings
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.sharedui.guide.GuideTargets
import org.churchpresenter.sharedui.guide.guideTarget
import javax.swing.JOptionPane
import org.churchpresenter.theme.elevationPalette
import org.churchpresenter.profiles.LocalSettingsDevMode
import org.churchpresenter.profiles.SettingsCard

private const val DANGER_EDGE_ALPHA = 0.3f

@Composable
fun SystemSettingsTab(
    settings: AppSettings = AppSettings(),
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit = {},
    companionServer: CompanionServer? = null,
) {
    val fileManager = FileManager()

    val setAllDirectories: (String) -> Unit = { dir ->
        onSettingsChange { s ->
            s.copy(
                bibleSettings = s.bibleSettings.copy(storageDirectory = dir),
                songSettings = s.songSettings.copy(storageDirectory = dir),
                pictureSettings = s.pictureSettings.copy(storageDirectory = dir),
                streamingSettings = s.streamingSettings.copy(lowerThirdFolder = dir),
                presentationStorageDirectory = dir,
                mediaStorageDirectory = dir,
                scheduleStorageDirectory = dir,
            )
        }
    }

    val scrollState = rememberScrollState()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(start = 16.dp, top = 16.dp, bottom = 22.dp)
                .padding(end = SettingsScrollbarGutter)
        ) {
            // Side by side once there is room for the storage rows at full width beside the
            // switches: a folder row is a path plus two buttons, and squeezing it to make space for
            // a column of toggles is the wrong trade. Below that the two stack, as they always did.
            val sideBySide = maxWidth >= SIDE_BY_SIDE_MIN_WIDTH
            // Wick's card is there once Wick is: in dev mode, or after Help → Show Helper.
            val wickAvailable = isWickAvailable(LocalSettingsDevMode.current, settings.helper)
            val storage: @Composable () -> Unit = {
                SystemStorageCard(
                    settings = settings,
                    onSettingsChange = onSettingsChange,
                    fileManager = fileManager,
                    onSetAll = setAllDirectories
                )
            }
            if (sideBySide) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(modifier = Modifier.weight(1f)) { storage() }
                    Column(
                        modifier = Modifier.width(SIDE_COLUMN_WIDTH),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        GeneralCard(settings, onSettingsChange)
                        if (LocalSettingsDevMode.current) DevModeCard(settings, onSettingsChange)
                        if (wickAvailable) HelperCard(settings, onSettingsChange)
                        ManageSettingsCard(companionServer)
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    storage()
                    GeneralCard(settings, onSettingsChange)
                    if (LocalSettingsDevMode.current) DevModeCard(settings, onSettingsChange)
                    if (wickAvailable) HelperCard(settings, onSettingsChange)
                    ManageSettingsCard(companionServer)
                }
            }
        }
        SettingsScrollbar(scrollState)
    }
}

/** The helper lamp: whether it is shown, whether it offers tips, and bringing back what was put away. */
@Composable
private fun HelperCard(
    settings: AppSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit
) {
    val helper = settings.helper
    val update: (HelperSettings) -> Unit = { next -> onSettingsChange { s -> s.copy(helper = next) } }
    SettingsCard(title = stringResource(Res.string.settings_helper_title)) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            GeneralToggleRow(
                label = Res.string.settings_helper_show,
                checked = helper.enabled,
                onCheckedChange = { update(helper.copy(enabled = it)) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            GeneralToggleRow(
                label = Res.string.settings_helper_tips,
                checked = helper.tipsEnabled,
                onCheckedChange = { update(helper.copy(tipsEnabled = it)) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            TextButton(
                onClick = { update(helper.resettingSuggestions()) },
                enabled = helper.dismissedSuggestions.isNotEmpty() || helper.snoozedUntil.isNotEmpty(),
                modifier = Modifier.padding(vertical = 4.dp)
            ) {
                Text(stringResource(Res.string.settings_helper_reset))
            }
        }
    }
}

/** Below this the storage rows lose more than the second column gains, so the cards stack. */
private val SIDE_BY_SIDE_MIN_WIDTH = 1100.dp

/** The right-hand column: wide enough for a switch row's label and its explanation. */
private val SIDE_COLUMN_WIDTH = 400.dp

/** One switch, with the sentence explaining what turning it on means. */
@Composable
internal fun GeneralToggleRow(
    label: StringResource,
    hint: String? = null,
    /** Why the last change did not take, shown under the label in the error colour. */
    problem: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .guideTarget(GuideTargets.settingsRow(label.key))
            .fillMaxWidth()
            .toggleRow(checked, onCheckedChange, interaction)
            .padding(vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(label),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (hint != null) {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            if (problem != null) {
                Text(
                    text = problem,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        RaisedSwitch(
            checked = checked,
            onCheckedChange = null,
            interactionSource = interaction,
            modifier = Modifier.minimumInteractiveComponentSize(),
        )
    }
}

/** The switch Launch at login drives: the app's [AutoStartManager], unless a test provides another. */
internal val LocalAutoStart = staticCompositionLocalOf<AutoStartSwitch> { AutoStartManager }

@Composable
private fun GeneralCard(
    settings: AppSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit
) {
    val scope = rememberCoroutineScope()
    SettingsCard(title = stringResource(Res.string.general)) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            // Launch at login — the OS registration is the source of truth, not settings.json
            val autoStart = LocalAutoStart.current
            // Asked off the event thread: on Windows it is the registry, through JNA's first load.
            var autoStartEnabled by remember { mutableStateOf(false) }
            LaunchedEffect(autoStart) { autoStartEnabled = withContext(Dispatchers.IO) { autoStart.isEnabled() } }
            // Says why a change did not take, until one does: a switch that only refuses to move
            // gets pressed again and again.
            var lastAutoStartChange by remember { mutableStateOf<AutoStartChange?>(null) }
            GeneralToggleRow(
                label = Res.string.launch_on_login,
                problem = when (lastAutoStartChange) {
                    AutoStartChange.REFUSED -> stringResource(Res.string.launch_on_login_refused)
                    AutoStartChange.FAILED -> stringResource(Res.string.launch_on_login_failed)
                    AutoStartChange.DONE, AutoStartChange.UNSUPPORTED, null -> null
                },
                checked = autoStartEnabled,
                onCheckedChange = { enabled ->
                    scope.launch {
                        val change = withContext(Dispatchers.IO) { autoStart.setEnabled(enabled) }
                        if (change == AutoStartChange.DONE) autoStartEnabled = enabled
                        lastAutoStartChange = change
                    }
                }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            GeneralToggleRow(
                label = Res.string.start_outputs_hidden,
                hint = stringResource(Res.string.start_outputs_hidden_hint),
                checked = settings.projectionSettings.startOutputsHidden,
                onCheckedChange = { hidden ->
                    onSettingsChange { s ->
                        s.copy(projectionSettings = s.projectionSettings.copy(startOutputsHidden = hidden))
                    }
                }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            GeneralToggleRow(
                label = Res.string.hide_cursor_on_outputs,
                hint = stringResource(Res.string.hide_cursor_on_outputs_hint),
                checked = settings.projectionSettings.hideCursorOnOutputs,
                onCheckedChange = { hide ->
                    onSettingsChange { s ->
                        s.copy(projectionSettings = s.projectionSettings.copy(hideCursorOnOutputs = hide))
                    }
                }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            OffscreenWebRow(settings, onSettingsChange)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            GeneralToggleRow(
                label = Res.string.overlay_end_clears_display,
                hint = stringResource(Res.string.overlay_end_clears_display_hint),
                checked = settings.projectionSettings.overlayEndClearsDisplay,
                onCheckedChange = { clears ->
                    onSettingsChange { s ->
                        s.copy(projectionSettings = s.projectionSettings.copy(overlayEndClearsDisplay = clears))
                    }
                }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            GeneralToggleRow(
                label = Res.string.focus_search_on_tab_open,
                hint = stringResource(Res.string.focus_search_on_tab_open_hint),
                checked = settings.keyboardShortcutSettings.focusSearchOnTabOpen,
                onCheckedChange = { on ->
                    onSettingsChange { s ->
                        s.copy(keyboardShortcutSettings = s.keyboardShortcutSettings.copy(focusSearchOnTabOpen = on))
                    }
                }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            TabLabelsRow(
                style = settings.tabLabelStyle,
                margin = settings.tabLabelMargin,
                onStyleChange = { style -> onSettingsChange { s -> s.copy(tabLabelStyle = style) } },
                onMarginChange = { margin -> onSettingsChange { s -> s.copy(tabLabelMargin = margin) } },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            GeneralToggleRow(
                label = Res.string.analytics_reporting,
                hint = stringResource(Res.string.analytics_reporting_hint),
                checked = settings.analyticsReportingEnabled,
                onCheckedChange = { enabled ->
                    CrashReporter.setReportingEnabled(enabled)
                    onSettingsChange { s -> s.copy(analyticsReportingEnabled = enabled) }
                }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            GeneralToggleRow(
                label = Res.string.macros_deck_show,
                hint = stringResource(Res.string.macros_deck_show_hint),
                checked = settings.showMacrosDeck,
                onCheckedChange = { on -> onSettingsChange { s -> s.copy(showMacrosDeck = on) } }
            )
        }
    }
}

/**
 * The options of features that are built but not ready for production (AGENT.md, "Dev mode only"),
 * apart from everything else, and shown only in dev mode: preview mode, and the Sentry test event.
 */
@Composable
private fun DevModeCard(
    settings: AppSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit
) {
    val scope = rememberCoroutineScope()
    SettingsCard(
        title = stringResource(Res.string.dev_mode_only),
        subtitle = stringResource(Res.string.dev_mode_only_hint),
        modifier = Modifier.testTag(DEV_MODE_CARD_TAG),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            GeneralToggleRow(
                label = Res.string.preview_mode,
                hint = stringResource(Res.string.preview_mode_hint),
                checked = settings.projectionSettings.previewModeEnabled,
                onCheckedChange = { on -> onSettingsChange { s -> s.withPreviewMode(on) } }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            OutputGuardRows(settings.projectionSettings, onSettingsChange)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            // Checks the crash-reporting pipeline end to end; there is nothing to send with reporting off.
            TestEventRow(scope, enabled = settings.analyticsReportingEnabled)
        }
    }
}

internal const val DEV_MODE_CARD_TAG = "system_dev_mode_card"

/**
 * The output guard's switches (docs/SHOW_CONTROL.md, Output isolation): whether a second process
 * keeps each output's last picture under it for when the app dies, and, while it does, whether it
 * also covers a frozen app.
 */
@Composable
private fun OutputGuardRows(
    projection: ProjectionSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
) {
    GeneralToggleRow(
        label = Res.string.output_guard,
        hint = stringResource(Res.string.output_guard_hint),
        checked = projection.outputGuardEnabled,
        onCheckedChange = { on ->
            onSettingsChange { s -> s.copy(projectionSettings = s.projectionSettings.copy(outputGuardEnabled = on)) }
        },
    )
    if (projection.outputGuardEnabled) {
        GeneralToggleRow(
            label = Res.string.output_guard_on_hang,
            hint = stringResource(Res.string.output_guard_on_hang_hint),
            checked = projection.outputGuardOnHang,
            onCheckedChange = { on ->
                onSettingsChange { s -> s.copy(projectionSettings = s.projectionSettings.copy(outputGuardOnHang = on)) }
            },
        )
    }
}

@Composable
private fun TestEventRow(scope: CoroutineScope, enabled: Boolean) {
    val testEventTitle = stringResource(Res.string.test_event_title)
    val testEventSentMsg = stringResource(Res.string.test_event_sent)
    val testEventFailedMsg = stringResource(Res.string.test_event_failed)
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(Res.string.send_test_event),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(Res.string.test_event_dev_only),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        RaisedButton(
            onClick = {
                scope.launch {
                    val ok = withContext(Dispatchers.IO) { CrashReporter.sendTestEvent() }
                    JOptionPane.showMessageDialog(
                        activeWindow(),
                        if (ok) testEventSentMsg else testEventFailedMsg,
                        testEventTitle,
                        if (ok) JOptionPane.INFORMATION_MESSAGE else JOptionPane.WARNING_MESSAGE
                    )
                }
            },
            enabled = enabled,
            modifier = Modifier.height(32.dp),
            shape = AppShape(8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            ),
            contentPadding = PaddingValues(horizontal = 15.dp)
        ) {
            Text(stringResource(Res.string.send_test_event), style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** Everything that acts on the settings file as a whole — kept apart, since two of them restart the app. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManageSettingsCard(companionServer: CompanionServer?) {
    val scope = rememberCoroutineScope()
    val exportTitle = stringResource(Res.string.export_settings)
    val exportSafeTitle = stringResource(Res.string.export_settings_no_passwords)
    val exportedSafeMsg = stringResource(Res.string.settings_exported_no_passwords)
    val secrets = SecretsChoice(
        question = stringResource(Res.string.import_settings_secrets),
        keep = stringResource(Res.string.import_settings_keep_secrets),
        useFile = stringResource(Res.string.import_settings_use_file_secrets),
        cancel = stringResource(Res.string.cancel),
    )
    val importTitle = stringResource(Res.string.import_settings)
    val resetTitle = stringResource(Res.string.reset_settings)
    val clearUploadsTitle = stringResource(Res.string.clear_remote_uploads)
    val exportedMsg = stringResource(Res.string.settings_exported)
    val exportFailedMsg = stringResource(Res.string.settings_export_failed)
    val importConfirmMsg = stringResource(Res.string.import_settings_confirm)
    val importFailedMsg = stringResource(Res.string.settings_import_failed)
    val resetConfirmMsg = stringResource(Res.string.reset_settings_confirm)
    val clearCacheMsg = stringResource(Res.string.clear_lottie_cache_confirm)
    val clearUploadsConfirmMsg = stringResource(Res.string.clear_remote_uploads_confirm)
    val uploadsClearedMsg = stringResource(Res.string.remote_uploads_cleared)

    SettingsCard(title = stringResource(Res.string.system_manage_settings)) {
        // Two rows: what saves or loads the file, then what destroys something. A weighted spacer
        // between them in one wrapping row stranded a red button at the far end of whichever line
        // it wrapped onto.
        Column(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 13.dp, bottom = 15.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            ManageRow {
                ManageButton(exportTitle) {
                    scope.launch { exportSettings(exportTitle, exportedMsg, exportFailedMsg) }
                }
                ManageButton(exportSafeTitle) {
                    scope.launch {
                        exportSettings(exportSafeTitle, exportedSafeMsg, exportFailedMsg, withoutSecrets = true)
                    }
                }
                ManageButton(importTitle) {
                    scope.launch {
                        importSettings(importTitle, importConfirmMsg, importFailedMsg, companionServer, secrets)
                    }
                }
            }
            ManageRow {
                ManageButton(clearUploadsTitle, danger = true) {
                    clearRemoteUploads(clearUploadsTitle, clearUploadsConfirmMsg, uploadsClearedMsg)
                }
                ManageButton(resetTitle, danger = true) {
                    resetAllSettings(resetTitle, resetConfirmMsg, clearCacheMsg, companionServer)
                }
            }
        }
    }
}

/** One wrapping line of the Manage settings buttons. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManageRow(content: @Composable FlowRowScope.() -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun ManageButton(text: String, danger: Boolean = false, onClick: () -> Unit) {
    KeyButton(
        onClick = onClick,
        modifier = Modifier.height(34.dp),
        shape = AppShape(8.dp),
        contentPadding = PaddingValues(horizontal = 15.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
        // Destructive: the palette's red-tinted key, whose label clears 4.5:1 in every theme, with
        // a faint red edge.
        fill = if (danger) elevationPalette().danger else null,
        border = if (danger) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = DANGER_EDGE_ALPHA))
        } else {
            null
        }
    ) {
        Text(text = text, style = MaterialTheme.typography.labelMedium)
    }
}
