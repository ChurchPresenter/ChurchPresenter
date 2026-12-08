package org.churchpresenter.dialogs

import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.rememberDialogState
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.icons.generated.resources.ic_app_icon
import org.jetbrains.compose.resources.painterResource
import org.churchpresenter.sharedui.utils.OwnedDialogWindow
import org.churchpresenter.sharedui.utils.uiScaledWindowSize
import org.churchpresenter.sharedui.utils.usableScreenArea

/**
 * The window a tool asks for: its title, its opening size, and what closing it does. A [maximized]
 * window opens filling the screen, and [size] is what it restores to.
 */
data class ToolWindowSpec(
    val title: String,
    val size: DpSize,
    val onClose: () -> Unit,
    val maximized: Boolean = false,
    /** The window comes to the front whenever this changes, and when it first opens. */
    val raiseKey: Any? = null,
)

/**
 * Opens the window a [ToolWindowSpec] describes and draws a tool in it. The app's is
 * [appToolWindowFrame]; a test passes one that draws in place, since it cannot open a window.
 */
typealias ToolWindowFrame = @Composable (spec: ToolWindowSpec, content: @Composable () -> Unit) -> Unit

/** The app's tool windows: real windows with the app icon, owned by the main window -- see [OwnedDialogWindow]. */
val appToolWindowFrame: ToolWindowFrame = { spec, content ->
    val area = if (spec.maximized) usableScreenArea(null) else null
    val size = uiScaledWindowSize(spec.size.width, spec.size.height)
    val state = rememberDialogState(
        position = area?.let { WindowPosition(it.x, it.y) } ?: WindowPosition(Alignment.Center),
        size = area?.let { DpSize(it.width, it.height) } ?: size,
    )
    OwnedDialogWindow(
        onCloseRequest = spec.onClose,
        state = state,
        title = spec.title,
        icon = painterResource(IconRes.drawable.ic_app_icon),
        raiseKey = spec.raiseKey,
    ) { content() }
}
