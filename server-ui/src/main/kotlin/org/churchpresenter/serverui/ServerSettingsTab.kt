package org.churchpresenter.serverui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.field.NumberField
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.FlatIconButtonSize
import org.churchpresenter.hosanna.composables.model.NumberFieldActions
import org.churchpresenter.hosanna.composables.model.NumberRange
import org.churchpresenter.hosanna.composables.selection.SwitchControl
import org.churchpresenter.server.CalendarSyncService
import org.churchpresenter.server.CompanionServer
import org.churchpresenter.server.ServerAddress
import org.churchpresenter.server.requestRestart
import org.churchpresenter.server.requestStart
import org.churchpresenter.server.requestStop
import org.churchpresenter.server.updateApiKey
import org.churchpresenter.server.updateDisplayHost
import org.churchpresenter.server.updateFileUploadEnabled
import org.churchpresenter.server.updateMaxMediaUploadMb
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.SERVER_PORTS
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.composables.SettingsScrollbar
import org.churchpresenter.sharedui.composables.SettingsScrollbarGutter
import org.churchpresenter.sharedui.composables.TooltipIconButton
import org.churchpresenter.sharedui.guide.GuideTargets
import org.churchpresenter.sharedui.guide.guideTarget
import org.churchpresenter.sharedui.utils.SystemClipboard
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.allow_file_upload
import org.churchpresenter.strings.generated.resources.allow_file_upload_description
import org.churchpresenter.strings.generated.resources.api_key_hint
import org.churchpresenter.strings.generated.resources.api_key_label
import org.churchpresenter.strings.generated.resources.api_key_protection
import org.churchpresenter.strings.generated.resources.browser_source_note_in_server_settings
import org.churchpresenter.strings.generated.resources.companion_server
import org.churchpresenter.strings.generated.resources.copy_api_key
import org.churchpresenter.strings.generated.resources.enable_server
import org.churchpresenter.strings.generated.resources.generate_api_key
import org.churchpresenter.strings.generated.resources.max_media_upload_description
import org.churchpresenter.strings.generated.resources.max_media_upload_label
import org.churchpresenter.strings.generated.resources.max_media_upload_minutes
import org.churchpresenter.strings.generated.resources.max_media_upload_under_minute
import org.churchpresenter.strings.generated.resources.open_tab_on_deck_upload
import org.churchpresenter.strings.generated.resources.open_tab_on_deck_upload_description
import org.churchpresenter.strings.generated.resources.server_description
import org.churchpresenter.strings.generated.resources.server_host_hint
import org.churchpresenter.strings.generated.resources.server_host_label
import org.churchpresenter.strings.generated.resources.server_host_note
import org.churchpresenter.strings.generated.resources.server_port
import org.churchpresenter.strings.generated.resources.server_port_note
import org.churchpresenter.strings.generated.resources.server_restart
import org.churchpresenter.strings.generated.resources.server_running
import org.churchpresenter.strings.generated.resources.server_stopped
import org.churchpresenter.strings.generated.resources.server_url_interface
import org.churchpresenter.strings.generated.resources.server_url_label
import org.churchpresenter.strings.generated.resources.server_url_next_address
import org.churchpresenter.strings.generated.resources.timer_step_decrease
import org.churchpresenter.strings.generated.resources.timer_step_increase
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.jetbrains.compose.resources.stringResource
import java.util.UUID
import kotlin.math.roundToInt

@Composable
fun ServerSettingsTab(
    settings: AppSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    companionServer: CompanionServer,
    remoteClientManager: RemoteClientManager,
    calendarSync: CalendarSyncService? = null,
    /** The relay calendar sync reaches when settings name none; the app passes its built-in one. */
    builtInRelayUrl: String = "",
) {
    val isRunning by companionServer.isRunning.collectAsState()
    val serverUrl by companionServer.serverUrl.collectAsState()
    val copyText: (String) -> Unit = { text ->
        SystemClipboard.copy(text)
    }

    LaunchedEffect(settings.serverSettings.apiKeyEnabled, settings.serverSettings.apiKey) {
        companionServer.updateApiKey(
            enabled = settings.serverSettings.apiKeyEnabled,
            key = settings.serverSettings.apiKey,
        )
    }

    LaunchedEffect(settings.serverSettings.fileUploadEnabled) {
        companionServer.updateFileUploadEnabled(settings.serverSettings.fileUploadEnabled)
    }

    LaunchedEffect(settings.serverSettings.scheduleViewEnabled) {
        companionServer.scheduleViewEnabled = settings.serverSettings.scheduleViewEnabled
    }

    LaunchedEffect(settings.serverSettings.webPlannerEnabled) {
        companionServer.planner.enabled = settings.serverSettings.webPlannerEnabled
    }

    LaunchedEffect(settings.serverSettings.maxMediaUploadMb) {
        companionServer.updateMaxMediaUploadMb(settings.serverSettings.maxMediaUploadMb)
    }

    val scrollState = rememberScrollState()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.surfaceVariant)
            .padding(spacing12),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(end = SettingsScrollbarGutter),
            verticalArrangement = Arrangement.spacedBy(CARD_GAP),
        ) {
            val server: @Composable () -> Unit = {
                ServerCard(
                    settings = settings,
                    onSettingsChange = onSettingsChange,
                    companionServer = companionServer,
                    isRunning = isRunning,
                    serverUrl = serverUrl,
                    copyText = copyText,
                )
            }
            val clients: @Composable () -> Unit = {
                RemoteClientsCard(companionServer = companionServer, remoteClientManager = remoteClientManager)
            }
            val calendar: (@Composable () -> Unit)? = calendarSync?.let { sync ->
                {
                    CalendarSyncCard(
                        settings = settings,
                        onSettingsChange = onSettingsChange,
                        sync = sync,
                        labelFor = remoteClientManager::getLabel,
                        builtInRelayUrl = builtInRelayUrl,
                    )
                }
            }
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                if (maxWidth >= TWO_COLUMNS_FROM) {
                    // Wide enough for two cards a row: the server and its clients on the left, the
                    // calendar on the right -- or the clients there, when there is no calendar.
                    Row(horizontalArrangement = Arrangement.spacedBy(CARD_GAP)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(CARD_GAP)) {
                            server()
                            if (calendar != null) clients()
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(CARD_GAP)) {
                            if (calendar != null) calendar() else clients()
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(CARD_GAP)) {
                        server()
                        clients()
                        calendar?.invoke()
                    }
                }
            }

            // The triggers run the full width: a row holds a name and up to three pairs of buttons.
            CompanionTriggersCard(
                settings = settings,
                isRunning = isRunning,
                serverUrl = serverUrl,
                copyText = copyText,
            )
        }
        SettingsScrollbar(scrollState)
    }
}

@Composable
private fun ServerCard(
    settings: AppSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    companionServer: CompanionServer,
    isRunning: Boolean,
    serverUrl: String,
    copyText: (String) -> Unit,
) {
    var hostText by remember(settings.serverSettings.serverHost) {
        mutableStateOf(settings.serverSettings.serverHost)
    }
    var apiKeyText by remember(settings.serverSettings.apiKey) {
        mutableStateOf(settings.serverSettings.apiKey)
    }
    val onEnable: (Boolean) -> Unit = { enable ->
        val port = settings.serverSettings.port
        // Off the event thread: a stop waits on Netty for over a second. The switch and the status
        // pill follow isRunning when the request has run.
        if (enable) {
            companionServer.requestStart(port, hostText.trim())
            onSettingsChange { s -> s.copy(serverSettings = s.serverSettings.copy(enabled = true, port = port)) }
        } else {
            companionServer.requestStop()
            onSettingsChange { s -> s.copy(serverSettings = s.serverSettings.copy(enabled = false)) }
        }
    }

    ServerSettingsCard(
        icon = Icons.Outlined.Dns,
        tint = AppTheme.colors.info,
        title = stringResource(Res.string.companion_server),
        description = stringResource(Res.string.server_description),
        titleExtra = {
            if (isRunning) {
                Pill(stringResource(Res.string.server_running), AppTheme.colors.success, dot = true)
            } else {
                Pill(stringResource(Res.string.server_stopped), AppTheme.colors.onSurfaceVariant, dot = true)
            }
        },
        actions = {
            val name = stringResource(Res.string.enable_server)
            SwitchControl(
                checked = isRunning,
                onCheckedChange = onEnable,
                modifier = Modifier.guideTarget(GuideTargets.SERVER_ENABLE).semantics { contentDescription = name },
            )
        },
    ) {
        CardBlock {
            if (isRunning && serverUrl.isNotBlank()) {
                ServerUrlRow(
                    serverUrl = serverUrl,
                    copyText = copyText,
                    apiKey = if (settings.serverSettings.apiKeyEnabled && apiKeyText.isNotBlank()) apiKeyText else null,
                    addresses = rememberServerAddresses(companionServer.devMode, serverUrl),
                    onHostPicked = { host ->
                        companionServer.updateDisplayHost(host)
                        onSettingsChange { s -> s.copy(serverSettings = s.serverSettings.copy(serverHost = host)) }
                    },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(spacing12)) {
                ServerPortField(
                    port = settings.serverSettings.port,
                    isRunning = isRunning,
                    onPort = { port ->
                        onSettingsChange { s -> s.copy(serverSettings = s.serverSettings.copy(port = port)) }
                    },
                    onRestart = { companionServer.requestRestart(settings.serverSettings.port, hostText.trim()) },
                )
                ServerHostField(
                    hostText = hostText,
                    isRunning = isRunning,
                    onHostText = { v ->
                        hostText = v
                        onSettingsChange { s -> s.copy(serverSettings = s.serverSettings.copy(serverHost = v.trim())) }
                    },
                    modifier = Modifier.weight(1f),
                )
            }
            if (!isRunning) DimText(stringResource(Res.string.server_port_note), small = true)
        }
        ApiKeySection(
            settings = settings,
            onSettingsChange = onSettingsChange,
            apiKeyText = apiKeyText,
            onApiKeyText = { apiKeyText = it },
            copyText = copyText,
        )
        FileUploadSection(settings = settings, onSettingsChange = onSettingsChange)
        if (settings.serverSettings.fileUploadEnabled) {
            SwitchBlock(
                title = stringResource(Res.string.open_tab_on_deck_upload),
                description = stringResource(Res.string.open_tab_on_deck_upload_description),
                checked = settings.serverSettings.openTabOnDeckUpload,
                onCheckedChange = { open ->
                    onSettingsChange { s -> s.copy(serverSettings = s.serverSettings.copy(openTabOnDeckUpload = open)) }
                },
            )
        }
        WebPageSections(settings, onSettingsChange, serverUrl = if (isRunning) serverUrl else "", copyText = copyText)
    }
}

@Composable
private fun ServerPortField(
    port: Int,
    isRunning: Boolean,
    onPort: (Int) -> Unit,
    onRestart: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing06)) {
        val portLabel = stringResource(Res.string.server_port)
        NumberField(
            value = port.toDouble(),
            onValueChange = { onPort(it.roundToInt()) },
            label = portLabel,
            range = NumberRange(SERVER_PORTS.first.toDouble(), SERVER_PORTS.last.toDouble()),
            actions = NumberFieldActions(
                increase = stringResource(Res.string.timer_step_increase, portLabel),
                decrease = stringResource(Res.string.timer_step_decrease, portLabel),
            ),
            modifier = Modifier.width(110.dp),
            enabled = !isRunning,
        )
        if (isRunning) {
            TooltipIconButton(
                painter = rememberVectorPainter(Icons.Outlined.Refresh),
                text = stringResource(Res.string.server_restart),
                onClick = onRestart,
                size = FlatIconButtonSize.Row,
            )
        }
    }
}

@Composable
private fun ServerHostField(
    hostText: String,
    isRunning: Boolean,
    onHostText: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(spacing04)) {
        TextField(
            value = hostText,
            onValueChange = onHostText,
            modifier = Modifier.fillMaxWidth(),
            enabled = !isRunning,
            label = stringResource(Res.string.server_host_label),
            placeholder = stringResource(Res.string.server_host_hint),
        )
        // Under the field, not beside its label: a note that wraps there pushes the field below the Port one.
        DimText(stringResource(Res.string.server_host_note), small = true)
    }
}

/** The address people actually copy, first: the URL in a monospace well, and its QR beside it. */
@Composable
internal fun ServerUrlRow(
    serverUrl: String,
    copyText: (String) -> Unit,
    apiKey: String?,
    addresses: List<ServerAddress>,
    onHostPicked: (String) -> Unit,
) {
    val shownHost = remember(serverUrl) { parseServerUrlHostPort(serverUrl).first }
    var showConnectionQrDialog by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(spacing06)) {
        FieldHeading(stringResource(Res.string.server_url_label))
        AddressRow(
            url = serverUrl,
            copyText = copyText,
            onShowQr = { showConnectionQrDialog = true },
            qrModifier = Modifier.guideTarget(GuideTargets.SERVER_QR),
        ) {
            if (addresses.size > 1) {
                TooltipIconButton(
                    painter = rememberVectorPainter(Icons.Outlined.SwapHoriz),
                    text = stringResource(Res.string.server_url_next_address),
                    onClick = { onHostPicked(nextHostOverride(addresses, shownHost)) },
                )
            }
        }
        addresses.firstOrNull { it.host == shownHost }?.let { shown ->
            DimText(stringResource(Res.string.server_url_interface, shown.interfaceName), small = true)
        }
    }
    if (showConnectionQrDialog) {
        ConnectionQrDialog(
            serverUrl = serverUrl,
            apiKey = apiKey,
            onDismiss = { showConnectionQrDialog = false },
        )
    }
}

@Composable
private fun ColumnScope.ApiKeySection(
    settings: AppSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    apiKeyText: String,
    onApiKeyText: (String) -> Unit,
    copyText: (String) -> Unit,
) {
    SwitchBlock(
        title = stringResource(Res.string.api_key_protection),
        description = stringResource(Res.string.browser_source_note_in_server_settings),
        checked = settings.serverSettings.apiKeyEnabled,
        onCheckedChange = { enabled ->
            onSettingsChange { s -> s.copy(serverSettings = s.serverSettings.copy(apiKeyEnabled = enabled)) }
        },
    ) {
        val setApiKey: (String) -> Unit = { key ->
            onApiKeyText(key)
            onSettingsChange { s -> s.copy(serverSettings = s.serverSettings.copy(apiKey = key)) }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing06)) {
            TextField(
                value = apiKeyText,
                onValueChange = setApiKey,
                label = stringResource(Res.string.api_key_label),
                modifier = Modifier.weight(1f),
                placeholder = stringResource(Res.string.api_key_hint),
            )
            FieldHeightKey(stringResource(Res.string.generate_api_key)) {
                setApiKey(UUID.randomUUID().toString().replace("-", ""))
            }
            FieldHeightKey(stringResource(Res.string.copy_api_key)) { copyText(apiKeyText) }
        }
    }
}

@Composable
private fun ColumnScope.FileUploadSection(
    settings: AppSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
) {
    SwitchBlock(
        title = stringResource(Res.string.allow_file_upload),
        description = stringResource(Res.string.allow_file_upload_description),
        checked = settings.serverSettings.fileUploadEnabled,
        onCheckedChange = { enabled ->
            onSettingsChange { s -> s.copy(serverSettings = s.serverSettings.copy(fileUploadEnabled = enabled)) }
        },
    ) {
        val maxMb = settings.serverSettings.maxMediaUploadMb
        val maxMbLabel = stringResource(Res.string.max_media_upload_label)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing10)) {
            NumberField(
                value = maxMb.toDouble(),
                onValueChange = { v ->
                    onSettingsChange { s ->
                        s.copy(serverSettings = s.serverSettings.copy(maxMediaUploadMb = v.roundToInt()))
                    }
                },
                label = maxMbLabel,
                range = MAX_UPLOAD_MB_RANGE,
                actions = NumberFieldActions(
                    increase = stringResource(Res.string.timer_step_increase, maxMbLabel),
                    decrease = stringResource(Res.string.timer_step_decrease, maxMbLabel),
                ),
                modifier = Modifier.width(200.dp),
            )
            val minutes = hdVideoMinutes(maxMb)
            DimText(
                if (minutes < 1) {
                    stringResource(Res.string.max_media_upload_under_minute)
                } else {
                    stringResource(Res.string.max_media_upload_minutes, minutes)
                },
                small = true,
            )
        }
        DimText(
            stringResource(Res.string.max_media_upload_description, Constants.DEFAULT_MAX_MEDIA_UPLOAD_MB),
            small = true,
        )
    }
}

/** A key as tall as the labelled field beside it, so the row reads as one line. */
@Composable
private fun FieldHeightKey(text: String, onClick: () -> Unit) {
    StandardButton(
        text = text,
        onClick = onClick,
        hierarchy = ButtonHierarchy.Secondary,
        intent = ButtonIntent.Neutral,
    )
}

/** About how many minutes of HD video [mb] megabytes hold, at roughly 140 MB a minute. */
internal fun hdVideoMinutes(mb: Int): Int = (mb / MB_PER_HD_MINUTE).roundToInt()

private val MAX_UPLOAD_MB_RANGE = NumberRange(1.0, 99999.0, step = 100.0)

private const val MB_PER_HD_MINUTE = 140.0
private val TWO_COLUMNS_FROM = 1100.dp
private val CARD_GAP = spacing08
