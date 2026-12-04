package org.churchpresenter.lottiegen.editor.ui

import org.churchpresenter.lottiegen.render.rememberTextGrouping
import org.churchpresenter.lottiegen.render.rememberShapedLottiePainter
import org.churchpresenter.lottiegen.lottie.PERCENT_SCALE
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
import org.churchpresenter.theme.AppShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.MaterialTheme
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import io.github.alexzhirkevich.compottie.LottieCompositionSpec
import io.github.alexzhirkevich.compottie.animateLottieCompositionAsState
import io.github.alexzhirkevich.compottie.rememberLottieComposition
import org.churchpresenter.lottiegen.ui.Strings
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.NumberRange
import org.churchpresenter.hosanna.composables.selection.Slider

/**
 * The preview's own chrome. Deliberately fixed rather than themed: this is the neutral ground a
 * generated lower third is judged against, and it must not change with the editor's theme.
 */
private val PREVIEW_BORDER = Color(0xFF2A2D35)
private val PREVIEW_BACKDROP = Color(0xFF10131A)

/**
 * The Style Editor's live preview — the generator PreviewPanel's Compottie mechanics
 * with play/seek state hoisted so the timeline scrub can drive it. (Deliberate copy:
 * the user-facing PreviewPanel must stay untouched.)
 */
@Composable
fun EditorPreview(
    jsonString: String?,
    aspectRatio: Float,
    isPlaying: Boolean,
    seek: Float,
    onPlayingChange: (Boolean) -> Unit,
    onSeekChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .aspectRatio(aspectRatio)
                    .fillMaxSize()
                    .clip(AppShape(4.dp))
                    .border(1.dp, PREVIEW_BORDER, AppShape(4.dp))
                    .background(PREVIEW_BACKDROP),
                contentAlignment = Alignment.Center
            ) {
                if (jsonString != null) {
                    val composition by rememberLottieComposition(jsonString) {
                        LottieCompositionSpec.JsonString(jsonString)
                    }
                    val progress by animateLottieCompositionAsState(
                        composition = composition,
                        isPlaying = isPlaying,
                        iterations = Int.MAX_VALUE
                    )

                    LaunchedEffect(progress) {
                        if (isPlaying) onSeekChange(progress)
                    }

                    // Compottie keeps the first progress lambda it is given, so it must read state, not a value.
                    val shown by rememberUpdatedState(if (isPlaying) progress else seek)
                    val grouped = rememberTextGrouping(jsonString)
                    composition?.let {
                        Image(
                            painter = rememberShapedLottiePainter(
                                composition = it,
                                progress = { shown },
                                grouped = grouped,
                            ),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else {
                    Text(
                        Strings.generating,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                icon = rememberVectorPainter(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow),
                contentDescription = if (isPlaying) Strings.editorPause else Strings.editorPlay,
                onClick = { onPlayingChange(!isPlaying) },
                hierarchy = ButtonHierarchy.Secondary,
                intent = ButtonIntent.Neutral,
            )

            Slider(
                value = seek.toDouble(),
                onValueChange = {
                    onSeekChange(it.toFloat())
                    onPlayingChange(false)
                },
                contentDescription = Strings.editorTimeline,
                modifier = Modifier.weight(1f),
                range = NumberRange(0.0, 1.0, step = SEEK_STEP, decimals = SEEK_DECIMALS),
            )

            Text(
                "%.0f%%".format(seek * PERCENT_SCALE),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private const val SEEK_STEP = 0.001
private const val SEEK_DECIMALS = 3
