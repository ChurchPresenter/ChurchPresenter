package org.churchpresenter.songs

import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogModalityType
import androidx.compose.ui.window.DialogWindow
import org.churchpresenter.sharedui.utils.LocalMainWindowState
import org.churchpresenter.sharedui.utils.OwnedDialogWindow
import org.churchpresenter.sharedui.utils.rememberCenteredDialogState

/**
 * What opens a song editor's window: [title] on it, [onClose] when it is closed, and [content]
 * drawn inside. The editors take one so that what they decide -- whether to open at all, what to
 * call the window, what goes in it -- can be driven by a test with a host that draws [content] in
 * place, since a `DialogWindow` cannot be composed on a headless machine.
 */
typealias EditorWindowHost =
    @Composable (title: String, onClose: () -> Unit, content: @Composable () -> Unit) -> Unit

/** The simplified editor's window: above the main window, but not blocking it. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun modelessEditorWindow(title: String, onClose: () -> Unit, content: @Composable () -> Unit) {
    DialogWindow(
        onCloseRequest = onClose,
        state = rememberCenteredDialogState(LocalMainWindowState.current, EDITOR_WIDTH.dp, EDITOR_HEIGHT.dp),
        title = title,
        resizable = true,
        modalityType = DialogModalityType.Modeless,
    ) {
        TakesKeyboard(window)
        content()
    }
}

/** The full editor's window, owned by the main window it was opened from. */
@Composable
internal fun ownedEditorWindow(title: String, onClose: () -> Unit, content: @Composable () -> Unit) {
    OwnedDialogWindow(
        onCloseRequest = onClose,
        state = rememberCenteredDialogState(LocalMainWindowState.current, EDITOR_WIDTH.dp, EDITOR_HEIGHT.dp),
        title = title,
        resizable = true,
    ) {
        TakesKeyboard(window)
        content()
    }
}

private const val EDITOR_WIDTH = 1280
private const val EDITOR_HEIGHT = 820
