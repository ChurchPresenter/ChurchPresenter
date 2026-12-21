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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import io.github.alexzhirkevich.compottie.LottieCompositionSpec
import io.github.alexzhirkevich.compottie.animateLottieCompositionAsState
import io.github.alexzhirkevich.compottie.rememberLottieComposition
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.NumberRange
import org.churchpresenter.hosanna.composables.selection.Slider
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.lottiegen.lottie.PERCENT_SCALE
import org.churchpresenter.lottiegen.render.rememberShapedLottiePainter
import org.churchpresenter.lottiegen.render.rememberTextGrouping
import org.churchpresenter.lottiegen.ui.Strings
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16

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
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(spacing16),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing12),
    ) {
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .aspectRatio(aspectRatio)
                    .fillMaxSize()
                    .clip(AppTheme.shapes.tag)
                    .border(1.dp, PREVIEW_BORDER, AppTheme.shapes.tag)
                    .background(PREVIEW_BACKDROP),
                contentAlignment = Alignment.Center,
            ) {
                if (jsonString != null) {
                    val composition by rememberLottieComposition(jsonString) {
                        LottieCompositionSpec.JsonString(jsonString)
                    }
                    val progress by animateLottieCompositionAsState(
                        composition = composition,
                        isPlaying = isPlaying,
                        iterations = Int.MAX_VALUE,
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
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                } else {
                    Text(
                        Strings.generating,
                        style = AppTheme.typography.body,
                        color = AppTheme.colors.onSurfaceVariant,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing08),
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
                style = AppTheme.typography.captionSmall,
                color = AppTheme.colors.onSurfaceVariant,
            )
        }
    }
}

private const val SEEK_STEP = 0.001
private const val SEEK_DECIMALS = 3
