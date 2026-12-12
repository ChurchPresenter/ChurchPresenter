package org.churchpresenter.sharedui.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import kotlinx.coroutines.flow.Flow
import java.awt.Dialog
import java.awt.Window
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import javax.swing.WindowConstants
import org.churchpresenter.diagnostics.UiActivity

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
    // The code that opened this dialog, named in a stall's report: opening a window can stall.
    val opener = remember { UiActivity.callerOf(OWNED_DIALOG_CLASS) }
    SwingDialog(
        create = {
            UiActivity.shared.note("dialog", opener)
            ComposeDialog(owner, Dialog.ModalityType.MODELESS).apply {
                name = opener
                this.title = title
                icon?.let { setIconImage(it.toAwtImage(density, LayoutDirection.Ltr)) }
                isResizable = resizable
                isAlwaysOnTop = alwaysOnTop
                defaultCloseOperation = WindowConstants.DO_NOTHING_ON_CLOSE
                addWindowListener(object : WindowAdapter() {
                    override fun windowClosing(e: WindowEvent) = currentOnClose()
                })
                DialogPlacement(this, owner).place(state)
                addComponentListener(StateWriter(state))
            }
        },
        dispose = ComposeDialog::dispose,
    ) {
        FollowState(DialogPlacement(window, owner), state)
        LaunchedEffect(raiseKey) {
            window.toFront()
            window.requestFocus()
        }
        CompositionLocalProvider(LocalToolWindowOwner provides window) { content() }
    }
}

private const val OWNED_DIALOG_CLASS = "org.churchpresenter.sharedui.utils.OwnedDialogWindowKt"

/** Moves and resizes the window when [state] is changed from the code. */
@Composable
internal fun FollowState(window: PlaceableWindow, state: DialogState) {
    LaunchedEffect(window, state) {
        followSize(snapshotFlow { state.size }, { window.width }, { window.height }, window::resizeTo)
    }
    LaunchedEffect(window, state) {
        followPosition(snapshotFlow { state.position }, { window.x }, { window.y }, window::moveTo)
    }
}

/** Whether a window [width] by [height] must be resized to follow [size]. */
internal fun needsResize(size: DpSize, width: Int, height: Int): Boolean =
    size.isSpecified && (width != size.width.value.toInt() || height != size.height.value.toInt())

/** Whether a window at [x], [y] must be moved to follow [position]. */
internal fun needsMove(position: WindowPosition.Absolute, x: Int, y: Int): Boolean =
    x != position.x.value.toInt() || y != position.y.value.toInt()

/** Resizes through [resize] each time [sizes] asks for a size the window is not already. */
internal suspend fun followSize(
    sizes: Flow<DpSize>,
    currentWidth: () -> Int,
    currentHeight: () -> Int,
    resize: (width: Int, height: Int) -> Unit,
) {
    sizes.collect { size ->
        if (needsResize(size, currentWidth(), currentHeight())) {
            resize(size.width.value.toInt(), size.height.value.toInt())
        }
    }
}

/** Moves through [move] each time [positions] asks for a place the window is not already at. */
internal suspend fun followPosition(
    positions: Flow<WindowPosition>,
    currentX: () -> Int,
    currentY: () -> Int,
    move: (x: Int, y: Int) -> Unit,
) {
    positions.collect { position ->
        if (position is WindowPosition.Absolute && needsMove(position, currentX(), currentY())) {
            move(position.x.value.toInt(), position.y.value.toInt())
        }
    }
}

/** Writes the window's size and place back to the [DialogState] when the person changes them. */
internal class StateWriter(private val state: DialogState) : ComponentAdapter() {
    override fun componentResized(e: ComponentEvent) {
        state.size = DpSize(e.component.width.dp, e.component.height.dp)
    }

    override fun componentMoved(e: ComponentEvent) {
        state.position = WindowPosition(e.component.x.dp, e.component.y.dp)
    }
}

/** What placing a window needs of it, so the choice of where is made without a window to ask. */
internal interface PlaceableWindow {
    val width: Int
    val height: Int
    val x: Int
    val y: Int
    fun resizeTo(width: Int, height: Int)
    fun packToContent()
    fun moveTo(x: Int, y: Int)
    fun centerOnOwner()
    fun letPlatformChoose()
}

/** Gives the window [state]'s size and place: packed if it has no size, centered on its owner if aligned. */
internal fun PlaceableWindow.place(state: DialogState) {
    val size = state.size
    if (size.isSpecified) resizeTo(size.width.value.toInt(), size.height.value.toInt()) else packToContent()
    when (val position = state.position) {
        is WindowPosition.Absolute -> moveTo(position.x.value.toInt(), position.y.value.toInt())
        is WindowPosition.Aligned -> centerOnOwner()
        else -> letPlatformChoose()
    }
}

private class DialogPlacement(private val dialog: Window, private val owner: Window?) : PlaceableWindow {
    override val width get() = dialog.width
    override val height get() = dialog.height
    override val x get() = dialog.x
    override val y get() = dialog.y
    override fun resizeTo(width: Int, height: Int) = dialog.setSize(width, height)
    override fun packToContent() = dialog.pack()
    override fun moveTo(x: Int, y: Int) = dialog.setLocation(x, y)
    override fun centerOnOwner() = dialog.setLocationRelativeTo(owner)
    override fun letPlatformChoose() = dialog.setLocationByPlatform(true)
}
