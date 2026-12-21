package org.churchpresenter.lottiegen.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.chip.FilterChip
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.lottiegen.editor.ui.EditorPreview
import org.churchpresenter.lottiegen.editor.ui.EditorTooltip
import org.churchpresenter.lottiegen.editor.ui.ElementInspector
import org.churchpresenter.lottiegen.editor.ui.ElementListPanel
import org.churchpresenter.lottiegen.editor.ui.ProjectToolbarActions
import org.churchpresenter.lottiegen.editor.ui.TestConfigPanel
import org.churchpresenter.lottiegen.editor.ui.TestMatrixView
import org.churchpresenter.lottiegen.editor.ui.TimelinePanel
import org.churchpresenter.lottiegen.ui.LottieGenTheme
import org.churchpresenter.lottiegen.ui.ProvideLottieGenPalette
import org.churchpresenter.lottiegen.ui.Strings
import org.churchpresenter.lottiegen.ui.paletteFrom
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16
import java.awt.Cursor

/** How far the spec/timeline splitter may be dragged, in dp. */
private const val MIN_LEFT_PANE_DP = 300f
private const val MAX_LEFT_PANE_DP = 700f

/**
 * Root composable of the developer-only Animation Style Editor. Opened from the main
 * app's Developer menu (embedded — inherits the host theme) or standalone via
 * `--editor` (wraps itself in LottieGenTheme). The user-facing generator App is
 * untouched by any of this.
 */
@Composable
fun StyleEditorApp(standalone: Boolean = false) {
    val scope = rememberCoroutineScope()
    val viewModel = remember(scope) { EditorViewModel(scope, EditorViewModel.templateSpec()) }

    val content: @Composable () -> Unit = { EditorContent(viewModel) }

    if (standalone) {
        LottieGenTheme { content() }
    } else {
        ProvideLottieGenPalette(paletteFrom(AppTheme.colors.materialScheme)) { content() }
    }
}

@Composable
private fun EditorContent(state: EditorState) {
    Panel(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            EditorToolbar(state)

            var leftPaneWidth by remember { mutableStateOf(380f) }
            val density = LocalDensity.current

            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                LeftPane(state, leftPaneWidth)

                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(4.dp)
                        .background(AppTheme.colors.outlineVariant)
                        .pointerHoverIcon(PointerIcon(Cursor(Cursor.E_RESIZE_CURSOR)))
                        .pointerInput(Unit) {
                            detectDragGestures { _, dragAmount ->
                                val deltaDp = with(density) { dragAmount.x.toDp().value }
                                leftPaneWidth = (leftPaneWidth + deltaDp).coerceIn(MIN_LEFT_PANE_DP, MAX_LEFT_PANE_DP)
                            }
                        },
                )

                RightPane(state)
            }

            if (state.statusText.isNotEmpty()) {
                Text(
                    state.statusText,
                    style = AppTheme.typography.caption,
                    color = AppTheme.colors.error,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = spacing12, vertical = spacing04),
                )
            }
        }
    }
}

@Composable
private fun EditorToolbar(state: EditorState) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = spacing12, vertical = spacing04),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = state.projectName + if (state.dirty) " *" else "",
            style = AppTheme.typography.title,
        )
        ProjectToolbarActions(state)
        Row(verticalAlignment = Alignment.CenterVertically) {
            EditorTooltip(Strings.editorTipModePreview) {
                FilterChip(
                    label = Strings.editorModePreview,
                    selected = !state.matrixMode,
                    onSelectedChange = { state.setMatrixModeEnabled(false) },
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            EditorTooltip(Strings.editorTipModeMatrix) {
                FilterChip(
                    label = Strings.editorModeMatrix,
                    selected = state.matrixMode,
                    onSelectedChange = { state.setMatrixModeEnabled(true) },
                )
            }
        }
    }
}

@Composable
private fun LeftPane(state: EditorState, widthDp: Float) {
    Column(
        modifier = Modifier
            .width(widthDp.dp)
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(spacing12),
    ) {
        ElementListPanel(state)
        ElementInspector(state)
    }
}

@Composable
private fun RightPane(state: EditorState) {
    var isPlaying by remember { mutableStateOf(true) }
    var seek by remember { mutableStateOf(0f) }

    Column(modifier = Modifier.fillMaxSize()) {
        if (state.matrixMode) {
            TestMatrixView(state, modifier = Modifier.weight(1f).fillMaxWidth())
        } else {
            EditorPreview(
                jsonString = state.generatedJson,
                aspectRatio = state.testConfig.canvasW.toFloat() / state.testConfig.canvasH.toFloat(),
                isPlaying = isPlaying,
                seek = seek,
                onPlayingChange = { isPlaying = it },
                onSeekChange = { seek = it },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
            TimelinePanel(
                state = state,
                seek = seek,
                onSeekChange = { seek = it },
                onPlayingChange = { isPlaying = it },
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 300.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing16),
        ) {
            TestConfigPanel(state)
        }
    }
}
