package org.churchpresenter.dialogs

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.bible_engine_detect
import org.churchpresenter.strings.generated.resources.bible_engine_host
import org.churchpresenter.strings.generated.resources.server_port
import org.churchpresenter.strings.generated.resources.bible_engine_run_local
import org.churchpresenter.strings.generated.resources.close
import org.churchpresenter.strings.generated.resources.stt_help_dev_mode
import org.churchpresenter.strings.generated.resources.stt_settings_dialog_title
import org.churchpresenter.sharedui.utils.LocalMainWindowState
import org.churchpresenter.theme.ProvideUiScale
import org.churchpresenter.sharedui.composables.StyledTextField
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BibleEngineSettings
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.sharedui.composables.LabeledCheckbox
import org.churchpresenter.sharedui.utils.rememberCenteredDialogState
import org.churchpresenter.settings.STTSettings
import org.churchpresenter.strings.generated.resources.stt_connect_on_startup
import org.churchpresenter.strings.generated.resources.stt_go_live_on_startup
import org.churchpresenter.strings.generated.resources.stt_go_live_on_startup_hint

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun STTSettingsDialog(
    appSettings: AppSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    onDismiss: () -> Unit,
    /** The window it opens in -- see [DialogFrame]. */
    frame: DialogFrame = appDialogFrame,
) {
    val mainWindowState = LocalMainWindowState.current
    // Only the Bible-engine options are left here -- everything about captions on screen is styled
    // per profile -- so the window opens at the size they need and grows if they ever outgrow it.
    val dialogWidth = 480.dp
    val dialogHeight = 220.dp
    val maxDialogHeight = 900.dp
    val density = LocalDensity.current
    val scrollState = rememberScrollState()
    val dialogState = rememberCenteredDialogState(mainWindowState, dialogWidth, dialogHeight)

    // Grow the window (never shrink) when content overflows the current viewport, instead of
    // relying on a single guessed-at fixed height — the scroll stays as a fallback beyond the cap.
    LaunchedEffect(scrollState.maxValue) {
        // A scroll state reads Int.MAX_VALUE until its content has been measured.
        if (scrollState.maxValue in 1 until Int.MAX_VALUE) {
            val overflow = with(density) { scrollState.maxValue.toDp() }
            val grown = (dialogState.size.height + overflow).coerceAtMost(maxDialogHeight)
            if (grown > dialogState.size.height) {
                dialogState.size = DpSize(dialogState.size.width, grown)
            }
        }
    }

    frame(
        DialogFrameSpec(
            onClose = onDismiss,
            state = dialogState,
            title = stringResource(Res.string.stt_settings_dialog_title),
            resizable = false,
        ),
    ) {
        ProvideUiScale {
            STTSettingsDialogContent(
                appSettings = appSettings,
                onSettingsChange = onSettingsChange,
                onDismiss = onDismiss,
                scrollState = scrollState,
            )
        }
    }
}

@Composable
internal fun STTSettingsDialogContent(
    appSettings: AppSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    onDismiss: () -> Unit,
    /** The window watches this to grow until nothing is cut off. */
    scrollState: ScrollState = rememberScrollState(),
) {
    val sttSettings = appSettings.sttSettings
    val engine = appSettings.bibleEngineSettings

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SttStartupFields(sttSettings, onSettingsChange)
                STTTabViewFields(sttSettings.tab, onSettingsChange)
                BibleEngineFields(engine, onSettingsChange)
                Spacer(Modifier.height(4.dp))
                RaisedButton(
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    shape = AppShape(6.dp),
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(stringResource(Res.string.close))
                }
            }
        }
    }

/** Captions on startup: connect when the app starts, and then put captions on air. */
@Composable
private fun ColumnScope.SttStartupFields(
    stt: STTSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
) {
    LabeledCheckbox(
        checked = stt.connectOnStartup,
        onCheckedChange = { on ->
            onSettingsChange { s -> s.copy(sttSettings = s.sttSettings.copy(connectOnStartup = on)) }
        },
        label = stringResource(Res.string.stt_connect_on_startup),
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.onSurface,
        spacing = 4.dp,
    )
    AnimatedVisibility(visible = stt.connectOnStartup) {
        Column {
            LabeledCheckbox(
                checked = stt.goLiveOnStartup,
                onCheckedChange = { on ->
                    onSettingsChange { s -> s.copy(sttSettings = s.sttSettings.copy(goLiveOnStartup = on)) }
                },
                label = stringResource(Res.string.stt_go_live_on_startup),
                modifier = Modifier.fillMaxWidth().padding(start = 24.dp),
                color = MaterialTheme.colorScheme.onSurface,
                spacing = 4.dp,
            )
            Text(
                stringResource(Res.string.stt_go_live_on_startup_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 48.dp),
            )
        }
    }
}

/** Scripture detection (the Bible Lookup Engine): whether it runs, its help mode and its address. */
@Composable
private fun ColumnScope.BibleEngineFields(
    engine: BibleEngineSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
) {
    // The engine starts with the STT connection.
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        LabeledCheckbox(
            checked = engine.enabled,
            onCheckedChange = {
                onSettingsChange { s ->
                    s.copy(bibleEngineSettings = s.bibleEngineSettings.copy(enabled = it))
                }
            },
            label = stringResource(Res.string.bible_engine_detect),
            color = MaterialTheme.colorScheme.onSurface,
        )
        // Toggle hidden for now — engine always runs locally (runLocal defaults true).
        // Flip to true to expose the local/remote choice again.
        @Suppress("KotlinConstantConditions")
        val showRunEngineLocallyToggle = false
        if (showRunEngineLocallyToggle) {
            Spacer(Modifier.weight(1f))
            LabeledCheckbox(
                checked = engine.runLocal,
                enabled = engine.enabled,
                onCheckedChange = {
                    onSettingsChange { s ->
                        s.copy(bibleEngineSettings = s.bibleEngineSettings.copy(runLocal = it))
                    }
                },
                label = stringResource(Res.string.bible_engine_run_local),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
    AnimatedVisibility(visible = engine.enabled) {
        LabeledCheckbox(
            checked = engine.helpDevMode,
            onCheckedChange = {
                onSettingsChange { s ->
                    s.copy(bibleEngineSettings = s.bibleEngineSettings.copy(helpDevMode = it))
                }
            },
            label = stringResource(Res.string.stt_help_dev_mode),
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.onSurface,
            spacing = 4.dp,
        )
    }
    AnimatedVisibility(visible = engine.enabled && !engine.runLocal) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StyledTextField(
                value = engine.host,
                onValueChange = {
                    onSettingsChange { s ->
                        s.copy(bibleEngineSettings = s.bibleEngineSettings.copy(host = it))
                    }
                },
                label = stringResource(Res.string.bible_engine_host),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            StyledTextField(
                value = engine.port.toString(),
                onValueChange = { v ->
                    v.toIntOrNull()?.let { p ->
                        onSettingsChange { s ->
                            s.copy(bibleEngineSettings = s.bibleEngineSettings.copy(port = p))
                        }
                    }
                },
                label = stringResource(Res.string.server_port),
                singleLine = true,
                modifier = Modifier.width(120.dp)
            )
        }
    }
}
