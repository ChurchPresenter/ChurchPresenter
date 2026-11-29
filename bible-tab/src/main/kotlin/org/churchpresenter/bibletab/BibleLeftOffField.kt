package org.churchpresenter.bibletab

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.delay
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.bible_left_off_name
import org.churchpresenter.strings.generated.resources.bible_left_off_placeholder
import org.churchpresenter.theme.components.SettingsTextField
import org.jetbrains.compose.resources.stringResource

internal const val BIBLE_LEFT_OFF_TAG = "bible_left_off"

/** How long the typing has to pause before the note is saved. */
private const val SAVE_AFTER_MS = 800L

/** The "Left off" note as the verse header is handed it. */
internal class BibleLeftOffNote(
    val text: String,
    val onSave: (String) -> Unit,
    /** Whether the caret is in the note, so the tab leaves the keys to it. */
    val onFocusChanged: (Boolean) -> Unit,
    /** Enter: the typing is over and the tab takes the keyboard back. */
    val onDone: () -> Unit,
)

/**
 * One line for where a weekly Bible study stopped. Only the operator sees it. Saved when the typing
 * pauses, on Enter, when the field loses focus and when it leaves the screen.
 */
@Composable
internal fun BibleLeftOffField(note: BibleLeftOffNote, modifier: Modifier = Modifier) {
    var typed by remember(note.text) { mutableStateOf(note.text) }
    // What the settings hold or have just been sent, so leaving the field twice over saves once.
    var sent by remember(note.text) { mutableStateOf(note.text) }
    val onSave by rememberUpdatedState(note.onSave)
    val onFocusChanged by rememberUpdatedState(note.onFocusChanged)
    val save = {
        if (typed != sent) {
            sent = typed
            onSave(typed)
        }
    }
    val saveOnLeave by rememberUpdatedState(save)

    LaunchedEffect(typed) {
        delay(SAVE_AFTER_MS)
        saveOnLeave()
    }
    DisposableEffect(Unit) {
        onDispose {
            saveOnLeave()
            onFocusChanged(false)
        }
    }

    val name = stringResource(Res.string.bible_left_off_name)
    val done = {
        save()
        note.onDone()
    }
    SettingsTextField(
        value = typed,
        onValueChange = { typed = it.replace("\n", " ") },
        modifier = modifier
            .testTag(BIBLE_LEFT_OFF_TAG)
            .semantics { contentDescription = name }
            .onFocusChanged {
                onFocusChanged(it.hasFocus)
                if (!it.hasFocus) saveOnLeave()
            }
            .onPreviewKeyEvent { event ->
                val enter = event.key == Key.Enter || event.key == Key.NumPadEnter
                if (enter && event.type == KeyEventType.KeyDown) done()
                enter
            },
        placeholder = {
            Text(
                text = stringResource(Res.string.bible_left_off_placeholder),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { done() }),
    )
}
