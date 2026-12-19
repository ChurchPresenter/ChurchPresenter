package org.churchpresenter.crossword.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.churchpresenter.crossword.data.ClueEntry
import org.churchpresenter.crossword.data.CrosswordEngine
import org.churchpresenter.crossword.data.Direction
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing01
import org.churchpresenter.theme.spacing12

@Composable
fun CrosswordPreview(clues: List<ClueEntry>, modifier: Modifier = Modifier) {
    val puzzle = CrosswordEngine.build(clues)

    Column(modifier = modifier.padding(spacing12).verticalScroll(rememberScrollState())) {
        if (puzzle == null) {
            Text(Strings.previewEmpty, style = AppTheme.typography.caption,
                color = AppTheme.colors.onSurfaceVariant)
        } else {
            for (r in 0 until puzzle.rows) {
                Row {
                    for (c in 0 until puzzle.cols) {
                        val cell = puzzle.grid[r to c]
                        PreviewCell(cell?.letter, cell?.clueNumber)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            val across = clues.filter { it.direction == Direction.ACROSS && it.answer.isNotBlank() }
            val down = clues.filter { it.direction == Direction.DOWN && it.answer.isNotBlank() }

            if (across.isNotEmpty()) {
                Text(Strings.cluesAcross, fontWeight = FontWeight.Bold, style = AppTheme.typography.captionStrong)
                across.forEach { Text("${it.number}. ${it.clue}", style = AppTheme.typography.caption) }
                Spacer(Modifier.height(8.dp))
            }
            if (down.isNotEmpty()) {
                Text(Strings.cluesDown, fontWeight = FontWeight.Bold, style = AppTheme.typography.captionStrong)
                down.forEach { Text("${it.number}. ${it.clue}", style = AppTheme.typography.caption) }
            }
        }
    }
}

@Composable
private fun PreviewCell(letter: Char?, clueNumber: Int?) {
    val cellSize = 28.dp
    Box(
        modifier = Modifier
            .size(cellSize)
            .background(if (letter != null) AppTheme.colors.paper else AppTheme.colors.onPaper)
            .border(0.5.dp, AppTheme.colors.paperLine)
    ) {
        if (letter != null) {
            if (clueNumber != null) {
                Text(
                    text = clueNumber.toString(),
                    fontSize = AppTheme.typography.gridNumber.fontSize,
                    color = AppTheme.colors.onPaper,
                    modifier = Modifier.align(Alignment.TopStart).padding(spacing01)
                )
            }
            Text(
                text = letter.toString(),
                fontSize = AppTheme.typography.caption.fontSize,
                fontWeight = FontWeight.Bold,
                color = AppTheme.colors.primary,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}
