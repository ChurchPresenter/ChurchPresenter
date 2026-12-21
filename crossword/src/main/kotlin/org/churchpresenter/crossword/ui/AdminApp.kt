package org.churchpresenter.crossword.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.surface.VerticalDivider
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16
import org.churchpresenter.theme.spacing20
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

/** How long a status line stays on screen before it clears itself. */
private const val STATUS_MESSAGE_MS = 3_000L

/** Clue-list marker: green when the engine placed the clue on the grid, amber when it could not. */

@Composable
private fun Tip(text: String, content: @Composable () -> Unit) {
    Tooltip(text = text, content = content)
}

@Composable
fun AdminApp() {
    val scope = rememberCoroutineScope()
    val state = remember(scope) { AdminState(scope) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            PUZZLES_DIR.mkdirs()
            ENCODED_DIR.mkdirs()
        }
        state.refreshLevels()
        state.levels.firstOrNull()?.let { state.loadLevel(it) }
    }

    // The folder is edited from outside this window too, so it is re-read rather than assumed.
    LaunchedEffect(Unit) {
        while (true) {
            delay(STATUS_MESSAGE_MS)
            state.refreshLevels()
        }
    }

    CrossTheme {
        Panel(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                LevelHeader(state)
                HorizontalDivider()
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    EditorPane(state, modifier = Modifier.weight(1f).fillMaxHeight())
                    VerticalDivider()
                    CrosswordPreview(
                        clues = state.parsed?.third ?: emptyList(),
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
                HorizontalDivider()
                ActionBar(state)
            }
        }
    }
}

@Composable
private fun LevelHeader(state: AdminState) {
    val index = state.levels.indexOf(state.currentLevel)
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = spacing16, vertical = spacing08),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Tip("Go to previous level") {
            IconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = Strings.navPrev,
                onClick = { state.loadLevel(state.levels[index - 1]) },
                hierarchy = ButtonHierarchy.Tertiary,
                enabled = index > 0,
            )
        }

        Text(
            text = if (state.levels.isEmpty()) {
                "No levels"
            } else {
                "Level ${state.currentLevel}  (${index + 1} / ${state.levels.size})"
            },
            style = AppTheme.typography.title,
            modifier = Modifier.padding(horizontal = spacing08),
        )

        Tip("Go to next level") {
            IconButton(
                icon = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = Strings.navNext,
                onClick = { state.loadLevel(state.levels[index + 1]) },
                hierarchy = ButtonHierarchy.Tertiary,
                enabled = index < state.levels.size - 1,
            )
        }

        Spacer(Modifier.width(16.dp))

        Tip("Create a new empty level and open it for editing") {
            StandardButton(
                text = Strings.newLevel,
                onClick = { state.newLevel() },
                hierarchy = ButtonHierarchy.Secondary,
            )
        }

        Spacer(Modifier.width(16.dp))

        TextField(
            value = state.jumpText,
            onValueChange = { entered -> state.jumpText = entered.filter { it.isDigit() } },
            label = Strings.jumpTo,
            modifier = Modifier.width(100.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { state.jumpToLevel() }),
        )

        UnexportedWarnings(state)
    }
}

@Composable
private fun UnexportedWarnings(state: AdminState) {
    val templates = (state.unexportedLevels intersect state.templateLevels).sorted()
    val unexported = (state.unexportedLevels - state.templateLevels).sorted()
    if (templates.isNotEmpty()) {
        Spacer(Modifier.width(16.dp))
        Text(
            text = "⚠ Level ${templates.joinToString(", ")}: clues not yet entered",
            color = AppTheme.colors.tertiary,
            style = AppTheme.typography.captionSemiBold,
        )
    }
    if (unexported.isNotEmpty()) {
        Spacer(Modifier.width(16.dp))
        Text(
            text = "⚠ Level ${unexported.joinToString(", ")} not exported",
            color = AppTheme.colors.error,
            style = AppTheme.typography.captionSemiBold,
        )
    }
}

@Composable
private fun EditorPane(state: AdminState, modifier: Modifier = Modifier) {
    Box(modifier = modifier) {
        val editorStyle = AppTheme.typography.code
        TextField(
            value = state.rawText,
            onValueChange = { state.edit(it) },
            modifier = Modifier.fillMaxSize().padding(spacing12).padding(start = spacing16),
            placeholder = Strings.editorPlaceholder,
            multiline = true,
            fillHeight = true,
            textStyle = editorStyle,
        )
        ClueGutter(state, editorStyle)
    }
}

/**
 * The dot beside each clue line saying whether the engine could place it.
 *
 * Two lines are measured and `getLineTop(1)` taken, which is the inter-line spacing as it really
 * falls in a multiline field — the font's own line height is not the same number.
 */
@Composable
private fun BoxScope.ClueGutter(state: AdminState, editorStyle: TextStyle) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val lineHeightDp = remember(textMeasurer, density) {
        with(density) { textMeasurer.measure("A\nB", editorStyle).getLineTop(1).toDp() }
    }
    // 12dp outer padding + the field's 10dp inset above its first line
    Column(modifier = Modifier.align(Alignment.TopStart).padding(top = spacing20, start = spacing12)) {
        state.lineStatuses.forEach { placed ->
            Box(modifier = Modifier.height(lineHeightDp).width(16.dp)) {
                if (placed != null) {
                    Text(
                        text = if (placed) "●" else "⚠",
                        fontSize = AppTheme.typography.micro.fontSize,
                        color = if (placed) AppTheme.colors.success else AppTheme.colors.warning,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionBar(state: AdminState) {
    val scope = rememberCoroutineScope()
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = spacing16, vertical = spacing10),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Tip("Import a .txt plaintext puzzle file from disk into this level") {
            StandardButton(
                text = Strings.importTxt,
                onClick = {
                    openFileDialog("Load Plaintext", listOf("txt"))?.let { file ->
                        scope.launch {
                            state.edit(withContext(Dispatchers.IO) { file.readText(Charsets.UTF_8) })
                            state.say("Imported ${file.name}")
                        }
                    }
                },
                hierarchy = ButtonHierarchy.Secondary,
            )
        }

        Spacer(Modifier.width(8.dp))

        Tip("Decode and load the saved .xwp file for this level back into the editor") {
            StandardButton(
                text = Strings.loadXwp,
                onClick = { state.loadEncoded() },
                hierarchy = ButtonHierarchy.Secondary,
            )
        }

        Spacer(Modifier.width(8.dp))

        Tip("Encode and save this level as a .xwp file for use in the presenter") {
            StandardButton(
                text = Strings.exportXwp,
                onClick = { state.exportCurrent() },
                hierarchy = ButtonHierarchy.Primary,
            )
        }

        Spacer(Modifier.width(8.dp))

        Tip(
            "Build the crossword grid and renumber clues in reading order " +
                "(top→bottom, left→right). Also converts simplified formats to " +
                "standard layout.",
        ) {
            StandardButton(
                text = Strings.fixReorder,
                onClick = { state.fixReorder() },
                hierarchy = ButtonHierarchy.Secondary,
            )
        }

        Spacer(Modifier.width(16.dp))

        Tip("Export all levels to .xwp files in one go, skipping any that are invalid or still unedited") {
            StandardButton(
                text = Strings.exportAll,
                onClick = {
                    state.say(exportAllLevels())
                    state.refreshLevels()
                },
                hierarchy = ButtonHierarchy.Secondary,
            )
        }

        Spacer(Modifier.width(8.dp))

        Tip("Decode all .xwp files in the encoded/ folder back to plaintext .txt files") {
            StandardButton(
                text = Strings.decodeAll,
                onClick = {
                    state.say(decodeAllLevels())
                    state.refreshLevels()
                },
                hierarchy = ButtonHierarchy.Secondary,
            )
        }

        Spacer(Modifier.weight(1f))

        state.status?.let { message ->
            Text(
                text = message,
                color = if (state.statusIsError) {
                    AppTheme.colors.error
                } else {
                    AppTheme.colors.primary
                },
                style = AppTheme.typography.caption,
            )
        }
    }
}

private fun openFileDialog(title: String, extensions: List<String>): File? {
    val dialog = FileDialog(null as Frame?, title, FileDialog.LOAD)
    dialog.file = extensions.joinToString(";") { "*.$it" }
    dialog.isVisible = true
    val dir = dialog.directory ?: return null
    val file = dialog.file ?: return null
    return File(dir, file)
}
