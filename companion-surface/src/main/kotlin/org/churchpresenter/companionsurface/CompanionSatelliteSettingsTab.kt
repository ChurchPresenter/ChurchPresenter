package org.churchpresenter.companionsurface

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.companionsatellite.CompanionConnectionStatus
import org.churchpresenter.companionsatellite.CompanionSatelliteClient
import org.churchpresenter.core.models.companion.CompanionSurfacePlacement
import org.churchpresenter.core.models.companion.CompanionSurfaceSlot
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.field.NumberField
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.NumberFieldActions
import org.churchpresenter.hosanna.composables.model.NumberRange
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.CompanionSatelliteSettings
import org.churchpresenter.sharedui.composables.LabeledCheckbox
import org.churchpresenter.sharedui.composables.LabeledSwitch
import org.churchpresenter.sharedui.composables.SettingRow
import org.churchpresenter.sharedui.composables.SettingsScrollbar
import org.churchpresenter.sharedui.composables.SettingsScrollbarGutter
import org.churchpresenter.sharedui.composables.SettingsSection
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.atem_status_error
import org.churchpresenter.strings.generated.resources.companion_satellite_add_connection
import org.churchpresenter.strings.generated.resources.companion_satellite_autoconnect
import org.churchpresenter.strings.generated.resources.companion_satellite_bitmap_size
import org.churchpresenter.strings.generated.resources.companion_satellite_columns
import org.churchpresenter.strings.generated.resources.companion_satellite_companion_config_note
import org.churchpresenter.strings.generated.resources.companion_satellite_connect
import org.churchpresenter.strings.generated.resources.companion_satellite_connection_name
import org.churchpresenter.strings.generated.resources.companion_satellite_description
import org.churchpresenter.strings.generated.resources.companion_satellite_device_id
import org.churchpresenter.strings.generated.resources.companion_satellite_device_id_hint
import org.churchpresenter.strings.generated.resources.companion_satellite_disconnect
import org.churchpresenter.strings.generated.resources.companion_satellite_host
import org.churchpresenter.strings.generated.resources.companion_satellite_host_hint
import org.churchpresenter.strings.generated.resources.companion_satellite_left_sidebar_device_id
import org.churchpresenter.strings.generated.resources.companion_satellite_max_button_size
import org.churchpresenter.strings.generated.resources.companion_satellite_max_button_size_hint
import org.churchpresenter.strings.generated.resources.companion_satellite_product_name
import org.churchpresenter.strings.generated.resources.companion_satellite_reconnect_delay
import org.churchpresenter.strings.generated.resources.companion_satellite_remove_connection
import org.churchpresenter.strings.generated.resources.companion_satellite_right_sidebar_device_id
import org.churchpresenter.strings.generated.resources.companion_satellite_rows
import org.churchpresenter.strings.generated.resources.companion_satellite_settings
import org.churchpresenter.strings.generated.resources.companion_satellite_show_in
import org.churchpresenter.strings.generated.resources.companion_satellite_show_in_left_sidebar
import org.churchpresenter.strings.generated.resources.companion_satellite_show_in_right_sidebar
import org.churchpresenter.strings.generated.resources.companion_satellite_show_in_tab
import org.churchpresenter.strings.generated.resources.companion_satellite_status_connecting
import org.churchpresenter.strings.generated.resources.companion_satellite_status_disconnected
import org.churchpresenter.strings.generated.resources.server_port
import org.churchpresenter.strings.generated.resources.timer_step_decrease
import org.churchpresenter.strings.generated.resources.timer_step_increase
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing24
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private val RECONNECT_DELAY_RANGE = 500..600_000
private val GRID_RANGE = 1..99
private val BITMAP_RANGE = 1..1024
private val MAX_BUTTON_RANGE = 0..1000
private val PORT_FIELD_WIDTH = 110.dp

// Wide enough for each uppercase label on one line beside the arrows.
private val BITMAP_FIELD_WIDTH = 176.dp
private val MAX_BUTTON_FIELD_WIDTH = 200.dp
private val PLACEMENT_ROW_HEIGHT = 44.dp
private val PLACEMENT_LABEL_WIDTH = 156.dp
private val PLACEMENT_FIELD_INDENT = PLACEMENT_LABEL_WIDTH + 8.dp
private val PLACEMENT_ROW_GAP = spacing12

@Composable
fun CompanionSatelliteSettingsTab(
    settings: AppSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    viewModel: CompanionSatelliteViewModel? = null,
) {
    val connections = settings.companionSatelliteConnections

    fun updateConnection(id: String, block: CompanionSatelliteSettings.() -> CompanionSatelliteSettings) {
        onSettingsChange { s ->
            s.copy(
                companionSatelliteConnections = s.companionSatelliteConnections.map {
                    if (it.id == id) it.block() else it
                },
            )
        }
    }

    fun removeConnection(id: String) {
        onSettingsChange { s ->
            s.copy(companionSatelliteConnections = s.companionSatelliteConnections.filter { it.id != id })
        }
        viewModel?.removeConnection(id)
    }

    fun addConnection() {
        onSettingsChange { s ->
            s.copy(companionSatelliteConnections = s.companionSatelliteConnections + CompanionSatelliteSettings())
        }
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
            verticalArrangement = Arrangement.spacedBy(spacing12),
        ) {
            connections.forEach { connection ->
                CompanionConnectionCard(
                    connection = connection,
                    viewModel = viewModel,
                    canRemove = connections.size > 1,
                    onUpdate = { block -> updateConnection(connection.id, block) },
                    onRemove = { removeConnection(connection.id) },
                )
            }

            StandardButton(
                text = stringResource(Res.string.companion_satellite_add_connection),
                onClick = { addConnection() },
                hierarchy = ButtonHierarchy.Tertiary,
            )
        }
        SettingsScrollbar(scrollState)
    }
}

/** First enabled placement in Tab -> Left -> Right order — only used to pick which status to
 * display; unrelated to (and must not be confused with) the device-id derivation rule, which
 * always anchors the bare deviceId to TAB regardless of which placements are enabled. */
private fun primaryPlacement(connection: CompanionSatelliteSettings): CompanionSurfacePlacement? =
    CompanionSurfacePlacement.entries.firstOrNull { connection.isEnabled(it) }

@Composable
private fun CompanionConnectionCard(
    connection: CompanionSatelliteSettings,
    viewModel: CompanionSatelliteViewModel?,
    canRemove: Boolean,
    onUpdate: (CompanionSatelliteSettings.() -> CompanionSatelliteSettings) -> Unit,
    onRemove: () -> Unit,
) {
    SettingsSection(
        title = connection.name.ifBlank { stringResource(Res.string.companion_satellite_settings) },
        modifier = Modifier.fillMaxWidth().widthIn(max = 1150.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing24),
        ) {
            // Left column — connection details
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(Res.string.companion_satellite_description),
                    style = AppTheme.typography.caption,
                    color = AppTheme.colors.onSurface.copy(alpha = 0.7f),
                )
                Spacer(Modifier.height(12.dp))

                if (viewModel != null) {
                    CompanionConnectRow(connection, viewModel, onUpdate)
                    Spacer(Modifier.height(12.dp))
                }

                CompanionConnectionFields(connection, onUpdate)
            }

            // Right column — where this connection's grid appears, and each placement's own grid
            // shape (each enabled placement is its own device registration). Which page a placement
            // starts on and which sub-rectangle of a larger page it shows are configured in
            // Companion itself, not here — see the note below.
            Column(modifier = Modifier.weight(1f)) {
                CompanionPlacements(connection, onUpdate)
            }
        }

        Spacer(Modifier.height(8.dp))

        LabeledSwitch(
            checked = connection.autoConnect,
            onCheckedChange = { onUpdate { copy(autoConnect = it) } },
            label = stringResource(Res.string.companion_satellite_autoconnect),
            modifier = Modifier.fillMaxWidth(),
        )

        if (canRemove) {
            Spacer(Modifier.height(8.dp))
            StandardButton(
                text = stringResource(Res.string.companion_satellite_remove_connection),
                onClick = onRemove,
                hierarchy = ButtonHierarchy.Tertiary,
                intent = ButtonIntent.Critical,
            )
        }
    }
}

/** One placement's checkbox + (when checked) its own grid shape — each enabled placement is a
 * separate Companion device registration, so its grid size is independent too. Which page it
 * starts on and which sub-rectangle of a larger page it shows are deliberately not configured
 * here — Companion's own per-surface settings already cover that reliably (see the note shown
 * above these blocks in [CompanionConnectionCard]). Sizes are at least 1, the button cap at least 0
 * (no cap). */
@Composable
private fun CompanionPlacement(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    shape: PlacementShape,
    onShapeChange: (PlacementShape) -> Unit,
) {
    // The checkbox, rows and columns share the first line; bitmap size and the button cap share a
    // second line, lined up under the fields. horizontalScroll is the safety net if the window is
    // ever too narrow for either line.
    Column(verticalArrangement = Arrangement.spacedBy(spacing08)) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(spacing08),
        ) {
            LabeledCheckbox(
                checked = checked,
                onCheckedChange = onCheckedChange,
                label = label,
                modifier = Modifier.width(PLACEMENT_LABEL_WIDTH).height(PLACEMENT_ROW_HEIGHT),
            )
            if (checked) {
                CompanionNumberField(
                    stringResource(Res.string.companion_satellite_rows),
                    shape.rows,
                    GRID_RANGE,
                    { onShapeChange(shape.copy(rows = it)) },
                    Modifier.width(96.dp),
                )
                CompanionNumberField(
                    stringResource(Res.string.companion_satellite_columns),
                    shape.columns,
                    GRID_RANGE,
                    { onShapeChange(shape.copy(columns = it)) },
                    Modifier.width(96.dp),
                )
            }
        }
        if (checked) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    .padding(start = PLACEMENT_FIELD_INDENT),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(spacing08),
            ) {
                CompanionNumberField(
                    stringResource(Res.string.companion_satellite_bitmap_size),
                    shape.bitmapSize,
                    BITMAP_RANGE,
                    { onShapeChange(shape.copy(bitmapSize = it)) },
                    Modifier.width(BITMAP_FIELD_WIDTH),
                )
                CompanionNumberField(
                    stringResource(Res.string.companion_satellite_max_button_size),
                    shape.maxButtonSizeDp,
                    MAX_BUTTON_RANGE,
                    { onShapeChange(shape.copy(maxButtonSizeDp = it)) },
                    Modifier.width(MAX_BUTTON_FIELD_WIDTH),
                    helper = stringResource(Res.string.companion_satellite_max_button_size_hint),
                )
            }
        }
    }
}

/** A field's text, following [value] whenever it changes from outside -- and per connection [key]. */
@Composable
private fun rememberFieldText(key: String, value: Any): MutableState<String> =
    remember(key, value) { mutableStateOf(value.toString()) }

/** One placement's grid: rows, columns, the button bitmap size, and the largest a button is drawn. */
private data class PlacementShape(val rows: Int, val columns: Int, val bitmapSize: Int, val maxButtonSizeDp: Int)

/** A whole-number field over [range], its arrows named after [name] (the [label] when it has one). */
@Composable
private fun CompanionNumberField(
    label: String,
    value: Int,
    range: IntRange,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    name: String = label,
    helper: String? = null,
) {
    NumberField(
        value = value.toDouble(),
        onValueChange = { onChange(it.roundToInt()) },
        label = label,
        range = NumberRange(range.first.toDouble(), range.last.toDouble()),
        actions = NumberFieldActions(
            increase = stringResource(Res.string.timer_step_increase, name),
            decrease = stringResource(Res.string.timer_step_decrease, name),
        ),
        modifier = modifier,
        helper = helper,
    )
}

/** Connect or disconnect every placement of [connection], and say what needs attention. */
@Composable
private fun CompanionConnectRow(
    connection: CompanionSatelliteSettings,
    viewModel: CompanionSatelliteViewModel,
    onUpdate: (CompanionSatelliteSettings.() -> CompanionSatelliteSettings) -> Unit,
) {
    val primary = primaryPlacement(connection)
    val state = primary?.let { viewModel.connectionStates[CompanionSurfaceSlot(connection.id, it)] }
        ?: CompanionConnectionUiState(
            CompanionSurfaceSlot(connection.id, CompanionSurfacePlacement.TAB),
        )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing12),
    ) {
        if (
            state.status == CompanionConnectionStatus.CONNECTED ||
            state.status == CompanionConnectionStatus.CONNECTING
        ) {
            StandardButton(
                text = stringResource(Res.string.companion_satellite_disconnect),
                onClick = { viewModel.disconnectAll(connection) },
                hierarchy = ButtonHierarchy.Secondary,
                intent = ButtonIntent.Neutral,
            )
        } else {
            StandardButton(
                text = stringResource(Res.string.companion_satellite_connect),
                onClick = {
                    // Companion requires a non-empty DEVICEID ("Missing DEVICEID"
                    // otherwise) — generate one on the fly if the field was cleared,
                    // same as a brand-new connection already gets by default.
                    val effective = if (connection.deviceId.isBlank()) {
                        val generated = java.util.UUID.randomUUID().toString()
                        onUpdate { copy(deviceId = generated) }
                        connection.copy(deviceId = generated)
                    } else {
                        connection
                    }
                    viewModel.connectAll(effective)
                },
                enabled = connection.host.isNotBlank() && primary != null,
            )
        }

        // Only surface a status label when something needs attention — the
        // Connect/Disconnect button itself already reflects the connected state.
        if (state.status != CompanionConnectionStatus.CONNECTED) {
            val (statusText, statusColor) = when (state.status) {
                CompanionConnectionStatus.CONNECTING ->
                    stringResource(Res.string.companion_satellite_status_connecting) to
                        AppTheme.colors.warning
                CompanionConnectionStatus.ERROR ->
                    stringResource(Res.string.atem_status_error, state.errorMessage) to
                        AppTheme.colors.error
                else ->
                    stringResource(Res.string.companion_satellite_status_disconnected) to
                        AppTheme.colors.onSurface.copy(alpha = 0.6f)
            }
            Text(statusText, style = AppTheme.typography.caption, color = statusColor)
        }
    }
}

/** The connection's name, address, device ids, product name and reconnect delay. */
@Composable
private fun CompanionConnectionFields(
    connection: CompanionSatelliteSettings,
    onUpdate: (CompanionSatelliteSettings.() -> CompanionSatelliteSettings) -> Unit,
) {
    var hostText by rememberFieldText(connection.id, connection.host)
    var pendingPort by remember(connection.id, connection.port) { mutableStateOf(connection.port) }
    var portFocused by remember { mutableStateOf(false) }
    var portEntered by remember { mutableStateOf(false) }

    // Saved on Enter, on leaving the field or from its arrows, never per keystroke: each save
    // reconnects, and typing 70000 would otherwise save 7000 on the way -- a port nobody asked for.
    fun commitPort() {
        if (pendingPort != connection.port) onUpdate { copy(port = pendingPort) }
    }

    CompanionTextRow(
        Res.string.companion_satellite_connection_name,
        connection.id,
        connection.name,
        null,
        250.dp,
    ) { value -> onUpdate { copy(name = value) } }

    SettingRow(label = Res.string.companion_satellite_host) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing08),
            modifier = Modifier.widthIn(max = 350.dp),
        ) {
            TextField(
                value = hostText,
                onValueChange = {
                    hostText = it
                    onUpdate { copy(host = it) }
                },
                placeholder = stringResource(Res.string.companion_satellite_host_hint),
                modifier = Modifier.weight(1f),
            )
            CompanionNumberField(
                label = "",
                value = pendingPort,
                range = CompanionSatelliteClient.VALID_PORTS,
                onChange = { port ->
                    pendingPort = port
                    // The arrows never take focus, and Enter's own clamp lands here after it.
                    if (!portFocused || portEntered) commitPort()
                },
                modifier = Modifier.width(PORT_FIELD_WIDTH)
                    .onFocusChanged { state ->
                        if (portFocused && !state.hasFocus) commitPort()
                        portFocused = state.hasFocus
                    }
                    .onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown) {
                            portEntered = event.key == Key.Enter || event.key == Key.NumPadEnter
                            if (portEntered) commitPort()
                        }
                        false
                    },
                name = stringResource(Res.string.server_port),
            )
        }
    }

    val deviceIdHint = stringResource(Res.string.companion_satellite_device_id_hint)

    CompanionTextRow(
        Res.string.companion_satellite_device_id,
        connection.id,
        connection.deviceId,
        deviceIdHint,
        350.dp,
    ) { value -> onUpdate { copy(deviceId = value) } }

    CompanionTextRow(
        Res.string.companion_satellite_left_sidebar_device_id,
        connection.id,
        connection.leftSidebarDeviceId,
        deviceIdHint,
        350.dp,
    ) { value -> onUpdate { copy(leftSidebarDeviceId = value) } }

    CompanionTextRow(
        Res.string.companion_satellite_right_sidebar_device_id,
        connection.id,
        connection.rightSidebarDeviceId,
        deviceIdHint,
        350.dp,
    ) { value -> onUpdate { copy(rightSidebarDeviceId = value) } }

    CompanionTextRow(
        Res.string.companion_satellite_product_name,
        connection.id,
        connection.productName,
        null,
        250.dp,
    ) { value -> onUpdate { copy(productName = value) } }

    SettingRow(label = Res.string.companion_satellite_reconnect_delay) {
        CompanionNumberField(
            label = "",
            value = connection.reconnectDelayMs,
            range = RECONNECT_DELAY_RANGE,
            onChange = { onUpdate { copy(reconnectDelayMs = it) } },
            modifier = Modifier.width(140.dp),
            name = stringResource(Res.string.companion_satellite_reconnect_delay),
        )
    }
}

/** Where this connection's grid appears, and each placement's own grid shape. */
@Composable
private fun CompanionPlacements(
    connection: CompanionSatelliteSettings,
    onUpdate: (CompanionSatelliteSettings.() -> CompanionSatelliteSettings) -> Unit,
) {
    Text(
        stringResource(Res.string.companion_satellite_show_in),
        style = AppTheme.typography.body.copy(fontWeight = FontWeight.Medium),
    )
    Spacer(Modifier.height(2.dp))
    Text(
        stringResource(Res.string.companion_satellite_companion_config_note),
        style = AppTheme.typography.caption,
        color = AppTheme.colors.onSurface.copy(alpha = 0.6f),
    )
    Spacer(Modifier.height(12.dp))

    Column(verticalArrangement = Arrangement.spacedBy(PLACEMENT_ROW_GAP)) {
        CompanionPlacement(
            stringResource(Res.string.companion_satellite_show_in_tab),
            connection.showInTab,
            { onUpdate { copy(showInTab = it) } },
            PlacementShape(
                connection.tabRows,
                connection.tabColumns,
                connection.tabBitmapSize,
                connection.tabMaxButtonSizeDp,
            ),
        ) { shape ->
            onUpdate {
                copy(
                    tabRows = shape.rows,
                    tabColumns = shape.columns,
                    tabBitmapSize = shape.bitmapSize,
                    tabMaxButtonSizeDp = shape.maxButtonSizeDp,
                )
            }
        }

        CompanionPlacement(
            stringResource(Res.string.companion_satellite_show_in_left_sidebar),
            connection.showInLeftSidebar,
            { onUpdate { copy(showInLeftSidebar = it) } },
            PlacementShape(
                connection.leftSidebarRows,
                connection.leftSidebarColumns,
                connection.leftSidebarBitmapSize,
                connection.leftSidebarMaxButtonSizeDp,
            ),
        ) { shape ->
            onUpdate {
                copy(
                    leftSidebarRows = shape.rows,
                    leftSidebarColumns = shape.columns,
                    leftSidebarBitmapSize = shape.bitmapSize,
                    leftSidebarMaxButtonSizeDp = shape.maxButtonSizeDp,
                )
            }
        }

        CompanionPlacement(
            stringResource(Res.string.companion_satellite_show_in_right_sidebar),
            connection.showInRightSidebar,
            { onUpdate { copy(showInRightSidebar = it) } },
            PlacementShape(
                connection.rightSidebarRows,
                connection.rightSidebarColumns,
                connection.rightSidebarBitmapSize,
                connection.rightSidebarMaxButtonSizeDp,
            ),
        ) { shape ->
            onUpdate {
                copy(
                    rightSidebarRows = shape.rows,
                    rightSidebarColumns = shape.columns,
                    rightSidebarBitmapSize = shape.bitmapSize,
                    rightSidebarMaxButtonSizeDp = shape.maxButtonSizeDp,
                )
            }
        }
    }
}

/** One labelled text setting of a connection, saved on every keystroke. */
@Composable
private fun CompanionTextRow(
    label: StringResource,
    connectionId: String,
    value: String,
    placeholder: String?,
    maxWidth: Dp,
    onChange: (String) -> Unit,
) {
    var text by rememberFieldText(connectionId, value)
    SettingRow(label = label) {
        TextField(
            value = text,
            onValueChange = {
                text = it
                onChange(it)
            },
            placeholder = placeholder,
            modifier = Modifier.widthIn(max = maxWidth),
        )
    }
}
