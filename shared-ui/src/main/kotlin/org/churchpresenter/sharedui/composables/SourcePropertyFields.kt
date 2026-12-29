package org.churchpresenter.sharedui.composables

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.input.ImeAction
import org.churchpresenter.core.models.scene.SceneSource
import org.churchpresenter.core.models.scene.SourceTransform
import org.churchpresenter.hosanna.composables.field.TextField

@Composable
fun PropertyTextField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onValueChange: (String) -> Unit,
) {
    var text by remember(value) { mutableStateOf(value) }
    TextField(
        value = text,
        onValueChange = {
            text = it
            onValueChange(it)
        },
        label = label,
        modifier = modifier.fillMaxWidth(),
    )
}

/**
 * A text field that commits on Done or on losing focus, never per keystroke.
 *
 * For a value that is expensive to change — a network address, where every commit tears a
 * connection down and opens another — so typing one does not connect to each prefix of it.
 */
@Composable
fun PropertyCommitTextField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onCommit: (String) -> Unit,
) {
    var text by remember(value) { mutableStateOf(value) }
    var hasFocus by remember { mutableStateOf(false) }
    TextField(
        value = text,
        onValueChange = { text = it },
        label = label,
        modifier = modifier.fillMaxWidth().onFocusChanged { state ->
            if (hasFocus && !state.isFocused && text != value) onCommit(text.trim())
            hasFocus = state.isFocused
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { if (text != value) onCommit(text.trim()) }),
    )
}

fun updateName(source: SceneSource, name: String): SceneSource = when (source) {
    is SceneSource.ImageSource -> source.copy(name = name)
    is SceneSource.TextSource -> source.copy(name = name)
    is SceneSource.ColorSource -> source.copy(name = name)
    is SceneSource.VideoSource -> source.copy(name = name)
    is SceneSource.BrowserSource -> source.copy(name = name)
    is SceneSource.ShapeSource -> source.copy(name = name)
    is SceneSource.ClockSource -> source.copy(name = name)
    is SceneSource.QRCodeSource -> source.copy(name = name)
    is SceneSource.CameraSource -> source.copy(name = name)
    is SceneSource.ScreenCaptureSource -> source.copy(name = name)
    is SceneSource.NdiSource -> source.copy(name = name)
    is SceneSource.OmtSource -> source.copy(name = name)
    is SceneSource.BibleSource -> source.copy(name = name)
}

fun updateTransform(source: SceneSource, transform: SourceTransform): SceneSource = when (source) {
    is SceneSource.ImageSource -> source.copy(transform = transform)
    is SceneSource.TextSource -> source.copy(transform = transform)
    is SceneSource.ColorSource -> source.copy(transform = transform)
    is SceneSource.VideoSource -> source.copy(transform = transform)
    is SceneSource.BrowserSource -> source.copy(transform = transform)
    is SceneSource.ShapeSource -> source.copy(transform = transform)
    is SceneSource.ClockSource -> source.copy(transform = transform)
    is SceneSource.QRCodeSource -> source.copy(transform = transform)
    is SceneSource.CameraSource -> source.copy(transform = transform)
    is SceneSource.ScreenCaptureSource -> source.copy(transform = transform)
    is SceneSource.NdiSource -> source.copy(transform = transform)
    is SceneSource.OmtSource -> source.copy(transform = transform)
    is SceneSource.BibleSource -> source.copy(transform = transform)
}
