package org.churchpresenter.app.churchpresenter

import org.churchpresenter.theme.AppTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import org.churchpresenter.hosanna.composables.surface.Panel
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.icons.generated.resources.ic_app_icon
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.FloatingWindowBounds
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.detached_preview_title
import org.churchpresenter.strings.generated.resources.detached_schedule_title
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** How long a moved or resized window has to stay put before its bounds are saved. */
private const val BOUNDS_SAVE_DELAY_MS = 600L

/**
 * Opens a window for a popped-out panel: its [title], its [state] (position and size), what closing it
 * does ([onClose]) and what it holds. The real one is [panelWindow]; a test hands in a stand-in, since
 * a headless run has no display to open a window on.
 */
internal typealias DetachedWindowHost = @Composable (
    title: String,
    state: WindowState,
    onClose: () -> Unit,
    content: @Composable () -> Unit,
) -> Unit

/** The window a popped-out panel really gets. */
@Composable
internal fun panelWindow(title: String, state: WindowState, onClose: () -> Unit, content: @Composable () -> Unit) {
    Window(
        onCloseRequest = onClose,
        state = state,
        title = title,
        icon = painterResource(IconRes.drawable.ic_app_icon),
    ) { content() }
}

/**
 * The panels popped out of the main window (View → Layout), each in a window of its own: the schedule,
 * and the live preview at whatever width its window is. Closing a window docks its panel back, and
 * each window's position and size are kept for the next time.
 *
 * [windowFrame] dresses a new window as the main one is -- its theme and interface size -- since a
 * window starts from the display's own. [host] opens each window.
 */
@Composable
internal fun DetachedPanels(
    appSettings: AppSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    slots: MainDesktopPanelSlots,
    windowFrame: @Composable (content: @Composable () -> Unit) -> Unit,
    host: DetachedWindowHost = ::panelWindow,
) {
    if (appSettings.scheduleDetached) {
        DetachedPanelWindow(
            title = stringResource(Res.string.detached_schedule_title),
            bounds = appSettings.scheduleWindowBounds,
            windowFrame = windowFrame,
            host = host,
            onBoundsChange = { b -> onSettingsChange { it.copy(scheduleWindowBounds = b) } },
            onDock = { onSettingsChange { it.copy(scheduleDetached = false) } },
        ) {
            slots.scheduleSidebar(Modifier.fillMaxSize())
        }
    }
    if (appSettings.previewDetached) {
        DetachedPanelWindow(
            title = stringResource(Res.string.detached_preview_title),
            bounds = appSettings.previewWindowBounds,
            windowFrame = windowFrame,
            host = host,
            onBoundsChange = { b -> onSettingsChange { it.copy(previewWindowBounds = b) } },
            onDock = { onSettingsChange { it.copy(previewDetached = false) } },
        ) {
            // The preview sizes itself to a width it is handed; here, the window's.
            var widthPx by remember { mutableStateOf(0f) }
            Box(Modifier.fillMaxSize().onSizeChanged { widthPx = it.width.toFloat() }) {
                slots.previewSidebar(PreviewPanelGeometry(false, 1f, widthPx, widthPx))
            }
        }
    }
}

@Composable
private fun DetachedPanelWindow(
    title: String,
    bounds: FloatingWindowBounds,
    windowFrame: @Composable (content: @Composable () -> Unit) -> Unit,
    host: DetachedWindowHost,
    onBoundsChange: (FloatingWindowBounds) -> Unit,
    onDock: () -> Unit,
    content: @Composable () -> Unit,
) {
    val state = rememberWindowState(
        position = if (bounds.x >= 0) WindowPosition(bounds.x.dp, bounds.y.dp) else WindowPosition.PlatformDefault,
        size = DpSize(bounds.width.dp, bounds.height.dp),
    )
    val saveBounds by rememberUpdatedState(onBoundsChange)
    LaunchedEffect(state) {
        snapshotFlow { state.position to state.size }.collectLatest { (position, size) ->
            delay(BOUNDS_SAVE_DELAY_MS)
            if (position is WindowPosition.Absolute) {
                saveBounds(
                    FloatingWindowBounds(
                        x = position.x.value.toInt(),
                        y = position.y.value.toInt(),
                        width = size.width.value.toInt(),
                        height = size.height.value.toInt(),
                    )
                )
            }
        }
    }
    host(title, state, onDock) {
        windowFrame {
            Panel(modifier = Modifier.fillMaxSize(), color = AppTheme.colors.background) {
                content()
            }
        }
    }
}
