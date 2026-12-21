package org.churchpresenter.lottiegen.editor.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import io.github.alexzhirkevich.compottie.LottieCompositionSpec
import io.github.alexzhirkevich.compottie.rememberLottieComposition
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.lottiegen.editor.EditorState
import org.churchpresenter.lottiegen.editor.MatrixCell
import org.churchpresenter.lottiegen.render.rememberShapedLottiePainter
import org.churchpresenter.lottiegen.render.rememberTextGrouping
import org.churchpresenter.lottiegen.ui.Strings
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16

private val CellBorderColor = Color(0xFF2A2D35)
private val CellBackgroundColor = Color(0xFF10131A)

/**
 * The hard-constraints check grid: 12 static cells (3 alignments × logo × background),
 * each frozen at the end of the animate-in — no per-frame animation, so a full grid
 * stays cheap to keep on screen.
 */
@Composable
fun TestMatrixView(state: EditorState, modifier: Modifier = Modifier) {
    val cells = state.matrixCells
    val endOfInProgress = state.inFrames.toFloat() / state.totalFrames.toFloat()
    val aspect = state.testConfig.canvasW.toFloat() / state.testConfig.canvasH.toFloat()

    Column(
        modifier = modifier.padding(spacing16).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(spacing12),
    ) {
        if (cells.isEmpty()) {
            Text(
                Strings.generating,
                style = AppTheme.typography.body,
                color = AppTheme.colors.onSurfaceVariant,
            )
            return@Column
        }
        for (align in listOf("left", "center", "right")) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing08),
            ) {
                for (cell in cells.filter { it.align == align }) {
                    MatrixCellView(cell, endOfInProgress, aspect, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun MatrixCellView(cell: MatrixCell, progress: Float, aspect: Float, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = buildString {
                append(EditorLabels.align(cell.align))
                if (cell.logo) append(" · ${Strings.editorMatrixTagLogo}")
                if (cell.bg) append(" · ${Strings.editorMatrixTagBg}")
            },
            style = AppTheme.typography.captionSmall,
            color = AppTheme.colors.onSurfaceVariant,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspect)
                .clip(AppTheme.shapes.tag)
                .border(1.dp, CellBorderColor, AppTheme.shapes.tag)
                .background(CellBackgroundColor),
        ) {
            val composition by rememberLottieComposition(cell.json) {
                LottieCompositionSpec.JsonString(cell.json)
            }
            // Compottie keeps the first progress lambda it is given, so it must read state, not a value.
            val current by rememberUpdatedState(progress)
            val grouped = rememberTextGrouping(cell.json)
            composition?.let {
                Image(
                    painter = rememberShapedLottiePainter(composition = it, progress = { current }, grouped = grouped),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
