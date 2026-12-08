package org.churchpresenter.sharedui.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.awt.ComposeDialog
import androidx.compose.ui.awt.SwingDialog
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.window.DialogState
import androidx.compose.ui.window.DialogWindowScope
import androidx.compose.ui.window.WindowPosition
import java.awt.Dialog
import java.awt.Window
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import javax.swing.WindowConstants

/**
 * The window the app's dialogs and tool windows are owned by. Provided once where the main window's
 * content is composed, and again inside each [OwnedDialogWindow], so a dialog opened from a tool
 * window is owned by that window. Null (a test, a window run on its own) leaves them unowned.
 */
val LocalToolWindowOwner = staticCompositionLocalOf<Window?> { null }

/**
 * `DialogWindow`, owned by [LocalToolWindowOwner]: the system keeps it in front of its owner and in
 * front of nothing else, and the owner stays usable beside it (it is modeless). An unowned
 * `DialogWindow` dropped behind the main window the moment that was clicked.
 *
 * Takes what `DialogWindow` takes. [state] is followed both ways: setting its size or position moves
 * the window, and the person resizing or moving the window writes it back. The window comes to the
 * front when it opens and whenever [raiseKey] changes.
 */
@Composable
fun OwnedDialogWindow(
    onCloseRequest: () -> Unit,
    state: DialogState,
    title: String,
    icon: Painter? = null,
    resizable: Boolean = true,
    alwaysOnTop: Boolean = false,
    raiseKey: Any? = null,
    content: @Composable DialogWindowScope.() -> Unit,
) {
    val owner = LocalToolWindowOwner.current
    val density = LocalDensity.current
    val currentOnClose by rememberUpdatedState(onCloseRequest)
    SwingDialog(
        create = {
            ComposeDialog(owner, Dialog.ModalityType.MODELESS).apply {
                this.title = title
                icon?.let { setIconImage(it.toAwtImage(density, LayoutDirection.Ltr)) }
                isResizable = resizable
                isAlwaysOnTop = alwaysOnTop
                defaultCloseOperation = WindowConstants.DO_NOTHING_ON_CLOSE
                addWindowListener(object : WindowAdapter() {
                    override fun windowClosing(e: WindowEvent) = currentOnClose()
                })
                place(state, owner)
                addComponentListener(StateWriter(state))
            }
        },
        dispose = ComposeDialog::dispose,
    ) {
        FollowState(window, state)
        LaunchedEffect(raiseKey) {
            window.toFront()
            window.requestFocus()
        }
        CompositionLocalProvider(LocalToolWindowOwner provides window) { content() }
    }
}

/** Moves and resizes the window when [state] is changed from the code. */
@Composable
private fun FollowState(window: Window, state: DialogState) {
    LaunchedEffect(window, state) {
        snapshotFlow { state.size }.collect { size ->
            if (size.isSpecified && (window.width != size.width.value.toInt() || window.height != size.height.value.toInt())) {
                window.setSize(size.width.value.toInt(), size.height.value.toInt())
            }
        }
    }
    LaunchedEffect(window, state) {
        snapshotFlow { state.position }.collect { position ->
            if (position is WindowPosition.Absolute && (window.x != position.x.value.toInt() || window.y != position.y.value.toInt())) {
                window.setLocation(position.x.value.toInt(), position.y.value.toInt())
            }
        }
    }
}

/** Writes the window's size and place back to the [DialogState] when the person changes them. */
private class StateWriter(private val state: DialogState) : ComponentAdapter() {
    override fun componentResized(e: ComponentEvent) {
        state.size = DpSize(e.component.width.dp, e.component.height.dp)
    }

    override fun componentMoved(e: ComponentEvent) {
        state.position = WindowPosition(e.component.x.dp, e.component.y.dp)
    }
}

private fun ComposeDialog.place(state: DialogState, owner: Window?) {
    val size = state.size
    if (size.isSpecified) setSize(size.width.value.toInt(), size.height.value.toInt()) else pack()
    when (val position = state.position) {
        is WindowPosition.Absolute -> setLocation(position.x.value.toInt(), position.y.value.toInt())
        is WindowPosition.Aligned -> setLocationRelativeTo(owner)
        else -> setLocationByPlatform(true)
    }
}
