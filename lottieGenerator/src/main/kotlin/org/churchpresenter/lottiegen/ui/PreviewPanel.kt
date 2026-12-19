package org.churchpresenter.lottiegen.ui

import androidx.compose.ui.graphics.vector.rememberVectorPainter
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.hosanna.composables.button.CircularButton
import org.churchpresenter.lottiegen.render.rememberTextGrouping
import org.churchpresenter.lottiegen.render.rememberShapedLottiePainter
import org.churchpresenter.lottiegen.lottie.PERCENT_SCALE
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexzhirkevich.compottie.LottieCompositionSpec
import io.github.alexzhirkevich.compottie.animateLottieCompositionAsState
import io.github.alexzhirkevich.compottie.rememberLottieComposition
import org.churchpresenter.lottiegen.ui.components.LottieSlider
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16
import org.churchpresenter.theme.spacing24

/** Dotted outlines over the composition: where the host's text will go, so the margins can be judged. */
@Composable
private fun GuideOverlay(guides: List<PreviewGuide>, modifier: Modifier = Modifier) {
    val color = Tokens.Accent
    Canvas(modifier = modifier) {
        val dash = PathEffect.dashPathEffect(floatArrayOf(GUIDE_DASH_PX.dp.toPx(), GUIDE_GAP_PX.dp.toPx()))
        val stroke = Stroke(width = GUIDE_STROKE_PX.dp.toPx(), pathEffect = dash)
        guides.forEach { g ->
            drawRect(
                color = color,
                topLeft = Offset(g.left * size.width, g.top * size.height),
                size = Size(g.width * size.width, g.height * size.height),
                style = stroke,
            )
        }
    }
}

private const val GUIDE_DASH_PX = 4f
private const val GUIDE_GAP_PX = 3f
private const val GUIDE_STROKE_PX = 1f

/** The transparency checkerboard behind the composition. */
@Composable
private fun CheckerBoard(modifier: Modifier = Modifier) {
    // Read in composable scope: the draw block below is not composable, so it cannot resolve the
    // ambient palette itself.
    val background = Tokens.CanvasBg
    val checker = Tokens.CanvasChecker
    Canvas(modifier = modifier) {
        val cell = 11.dp.toPx()
        drawRect(background)
        var row = 0
        var y = 0f
        while (y < size.height) {
            var col = 0
            var x = 0f
            while (x < size.width) {
                if ((row + col) % 2 == 0) {
                    drawRect(
                        color = checker,
                        topLeft = Offset(x, y),
                        size = Size(
                            minOf(cell, size.width - x),
                            minOf(cell, size.height - y)
                        )
                    )
                }
                x += cell; col++
            }
            y += cell; row++
        }
    }
}

/** The transport's play/pause: the app's large round primary button, as on its own tabs. */
@Composable
internal fun PlayButton(isPlaying: Boolean, onClick: () -> Unit) {
    CircularButton(
        icon = rememberVectorPainter(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow),
        contentDescription = if (isPlaying) Strings.previewPause else Strings.previewPlay,
        onClick = onClick,
        size = IconButtonSize.Large,
        hierarchy = ButtonHierarchy.Primary,
        intent = ButtonIntent.Default,
    )
}

@Composable
fun PreviewPanel(
    jsonString: String?,
    aspectRatio: Float,
    statusText: String,
    canvasW: Int = 0,
    canvasH: Int = 0,
    durationSeconds: Float = 0f,
    /** The canvas card's corner. A full-band template wants 0 so its own corners are what shows. */
    /** Regions to outline over the composition; none by default. */
    guides: List<PreviewGuide> = emptyList(),
    /** The stretch of the timeline, as fractions, the outlines are shown for. */
    guideWindow: ClosedFloatingPointRange<Float> = 0f..1f,
) {
    var isPlaying by remember { mutableStateOf(true) }
    var seekValue by remember { mutableStateOf(0f) }

    Column(modifier = Modifier.fillMaxSize().background(Tokens.PreviewBg)) {
        PreviewHeader(canvasW, canvasH, durationSeconds, seekValue)
        Divider()
        PreviewCanvas(
            jsonString = jsonString,
            aspectRatio = aspectRatio,
            isPlaying = isPlaying,
            seekValue = seekValue,
            onProgress = { seekValue = it },
            guides = guides,
            guideWindow = guideWindow,
            modifier = Modifier.fillMaxWidth().weight(1f).padding(spacing24),
        )
        if (statusText.isNotEmpty()) {
            Text(
                statusText,
                modifier = Modifier.fillMaxWidth().padding(horizontal = spacing16, vertical = spacing02),
                fontSize = AppTheme.typography.captionSmall.fontSize,
                color = Tokens.DimText,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }
        Divider()
        TransportBar(
            isPlaying = isPlaying,
            seekValue = seekValue,
            onPlayPause = { isPlaying = !isPlaying },
            onSeek = { seekValue = it; isPlaying = false },
        )
    }
}

@Composable
private fun Divider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Tokens.PreviewDivider))
}

/** The caption, the canvas size, and a live elapsed/total badge driven by the scrub position. */
@Composable
private fun PreviewHeader(canvasW: Int, canvasH: Int, durationSeconds: Float, seekValue: Float) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(Tokens.HeaderHeight)
            .padding(horizontal = spacing16),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing10)
    ) {
        Text(
            Strings.previewLabel,
            fontSize = AppTheme.typography.captionSmall.fontSize,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.99.sp,
            color = Tokens.HintText
        )
        if (canvasW > 0 && canvasH > 0) {
            Text("$canvasW × $canvasH", fontSize = AppTheme.typography.captionSmall.fontSize, color = Tokens.DimText,
                maxLines = 1)
        }
        Spacer(Modifier.weight(1f))
        if (durationSeconds > 0f) {
            Row(
                modifier = Modifier
                    .clip(Tokens.ChipShape)
                    .background(Tokens.BadgeBg)
                    .border(1.dp, Tokens.BadgeBorder, Tokens.ChipShape)
                    .padding(horizontal = spacing08, vertical = spacing04),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing06)
            ) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(Tokens.LiveDot))
                Text(
                    "%.1fs / %.1fs".format(seekValue * durationSeconds, durationSeconds),
                    fontSize = AppTheme.typography.captionSmall.fontSize,
                    color = Tokens.ValueText,
                    maxLines = 1
                )
            }
        }
    }
}

/** The checkerboard, and the composition drawn on it once one has been generated. */
@Composable
private fun PreviewCanvas(
    jsonString: String?,
    aspectRatio: Float,
    isPlaying: Boolean,
    seekValue: Float,
    onProgress: (Float) -> Unit,
    modifier: Modifier = Modifier,
    guides: List<PreviewGuide> = emptyList(),
    guideWindow: ClosedFloatingPointRange<Float> = 0f..1f,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .aspectRatio(aspectRatio)
                .fillMaxSize()
                .clip(AppTheme.shapes.panel)
                .border(1.dp, Tokens.CardBorder, AppTheme.shapes.panel),
            contentAlignment = Alignment.Center
        ) {
            CheckerBoard(Modifier.fillMaxSize())
            if (jsonString == null) {
                Text(Strings.generating, fontSize = AppTheme.typography.label.fontSize, color = Tokens.UnitText)
                return@Box
            }
            val composition by rememberLottieComposition(jsonString) {
                LottieCompositionSpec.JsonString(jsonString)
            }
            val progress by animateLottieCompositionAsState(
                composition = composition,
                isPlaying = isPlaying,
                iterations = Int.MAX_VALUE
            )
            LaunchedEffect(progress) {
                if (isPlaying) onProgress(progress)
            }
            val shown = if (isPlaying) progress else seekValue
            // Compottie keeps the first progress lambda it is given, so it must read state, not a value.
            val currentShown by rememberUpdatedState(shown)
            val grouped = rememberTextGrouping(jsonString)
            composition?.let {
                Image(
                    painter = rememberShapedLottiePainter(
                        composition = it,
                        progress = { currentShown },
                        grouped = grouped,
                    ),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
            // The box is the canvas's own aspect, so a fraction of it is a fraction of the canvas.
            // The outlines come and go with the text they stand for.
            if (guides.isNotEmpty() && shown in guideWindow) GuideOverlay(guides, Modifier.fillMaxSize())
        }
    }
}

/** Play/pause, the scrub bar, and the position as a percentage. */
@Composable
private fun TransportBar(
    isPlaying: Boolean,
    seekValue: Float,
    onPlayPause: () -> Unit,
    onSeek: (Float) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = spacing16, end = spacing16, top = spacing12, bottom = spacing16),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing12)
    ) {
        PlayButton(isPlaying, onPlayPause)
        LottieSlider(
            value = seekValue,
            onValueChange = onSeek,
            valueRange = 0f..1f,
            contentDescription = Strings.previewSeek,
            modifier = Modifier.weight(1f),
            valueText = "%.0f%%".format(seekValue * PERCENT_SCALE),
        )
    }
}
