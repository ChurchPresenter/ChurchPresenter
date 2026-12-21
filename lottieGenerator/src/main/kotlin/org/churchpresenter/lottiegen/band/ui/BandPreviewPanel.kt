package org.churchpresenter.lottiegen.band.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.alexzhirkevich.compottie.LottieCompositionSpec
import io.github.alexzhirkevich.compottie.animateLottieCompositionAsState
import io.github.alexzhirkevich.compottie.rememberLottieComposition
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.lottiegen.band.BibleLottieGenViewModel
import org.churchpresenter.lottiegen.render.rememberShapedLottiePainter
import org.churchpresenter.lottiegen.render.rememberTextGrouping
import org.churchpresenter.lottiegen.ui.PlayButton
import org.churchpresenter.lottiegen.ui.PreviewGuide
import org.churchpresenter.lottiegen.ui.Strings
import org.churchpresenter.lottiegen.ui.Tokens
import org.churchpresenter.lottiegen.ui.components.LottieSlider
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16

private val STAGE_MAX_WIDTH = 880.dp
private const val GUIDE_DASH = 4f
private const val GUIDE_GAP = 3f
private const val GUIDE_ALPHA = 0.55f

/**
 * The band generator's right pane: the composition on a plain stage at the band's own aspect,
 * a clock over it, and under it a scrubber marked where each phase begins.
 */
@Composable
internal fun BandPreviewPanel(viewModel: BibleLottieGenViewModel) {
    var isPlaying by remember { mutableStateOf(true) }
    var seekValue by remember { mutableStateOf(0f) }
    val cfg = viewModel.config
    val total = viewModel.timeline.totalSeconds
    Column(modifier = Modifier.fillMaxSize().background(Tokens.PreviewBg)) {
        Row(
            modifier = Modifier.fillMaxWidth().height(38.dp).padding(horizontal = spacing12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing08),
        ) {
            Caption(Strings.previewLabel)
            Text(
                "${cfg.canvasW} × ${cfg.canvasH}",
                fontSize = AppTheme.typography.captionSmall.fontSize,
                color = Tokens.DimText,
                maxLines = 1,
            )
            Box(Modifier.weight(1f))
            Text(
                "%.1fs / %.1fs".format(seekValue * total, total),
                style = AppTheme.typography.captionSmallBold,
                color = Tokens.Accent,
                maxLines = 1,
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Tokens.PreviewDivider))
        Box(Modifier.fillMaxWidth().weight(1f).padding(spacing16), contentAlignment = Alignment.Center) {
            Stage(
                viewModel = viewModel,
                aspectRatio = cfg.canvasW.toFloat() / cfg.canvasH.toFloat(),
                isPlaying = isPlaying,
                seekValue = seekValue,
                onProgress = { seekValue = it },
                guides = viewModel.slotGuides,
                guideWindow = viewModel.textWindow,
            )
        }
        if (viewModel.statusText.isNotEmpty()) {
            Text(
                viewModel.statusText,
                modifier = Modifier.fillMaxWidth().padding(horizontal = spacing16, vertical = spacing02),
                fontSize = AppTheme.typography.captionSmall.fontSize,
                color = Tokens.DimText,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Tokens.PreviewDivider))
        Transport(
            viewModel = viewModel,
            isPlaying = isPlaying,
            seekValue = seekValue,
            onPlayPause = { isPlaying = !isPlaying },
            onSeek = {
                seekValue = it
                isPlaying = false
            },
        )
    }
}

/** The composition, drawn to fit the band's aspect, with the slot outlines over it while the text is up. */
@Composable
private fun Stage(
    viewModel: BibleLottieGenViewModel,
    aspectRatio: Float,
    isPlaying: Boolean,
    seekValue: Float,
    onProgress: (Float) -> Unit,
    guides: List<PreviewGuide>,
    guideWindow: ClosedFloatingPointRange<Float>,
) {
    // Clipped: a band sliding in from off-canvas is drawn past the stage otherwise, over the panel.
    Box(
        Modifier.widthIn(max = STAGE_MAX_WIDTH).fillMaxWidth().aspectRatio(aspectRatio).clipToBounds(),
        contentAlignment = Alignment.Center,
    ) {
        val jsonString = viewModel.generatedJson
        if (jsonString == null) {
            Text(Strings.generating, fontSize = AppTheme.typography.label.fontSize, color = Tokens.UnitText)
            return@Box
        }
        val composition by rememberLottieComposition(jsonString) { LottieCompositionSpec.JsonString(jsonString) }
        // The typewriter and the ticker are the player's to drive; the preview drives them the same way.
        val grouped = rememberTextGrouping(jsonString)
        val textMotion = rememberPreviewTextMotion(viewModel.config, viewModel.timeline, jsonString)
        val progress by animateLottieCompositionAsState(
            composition = composition,
            isPlaying = isPlaying,
            iterations = Int.MAX_VALUE,
        )
        LaunchedEffect(progress) { if (isPlaying) onProgress(progress) }
        val shown = if (isPlaying) progress else seekValue
        // Compottie keeps the first progress lambda it is given, so it must read state, not a value.
        val currentShown by rememberUpdatedState(shown)
        composition?.let {
            Image(
                painter = rememberShapedLottiePainter(
                    composition = it,
                    progress = { currentShown },
                    grouped = grouped,
                    dynamicProperties = textMotion,
                ),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
        // The box is the canvas's own aspect, so a fraction of it is a fraction of the canvas;
        // the outlines come and go with the text they stand for.
        if (guides.isNotEmpty() && shown in guideWindow) {
            val color = Tokens.Accent.copy(alpha = GUIDE_ALPHA)
            Canvas(Modifier.fillMaxSize()) {
                val stroke = Stroke(
                    width = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(GUIDE_DASH.dp.toPx(), GUIDE_GAP.dp.toPx())),
                )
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
    }
}

/**
 * Play/pause, the scrubber over the Motion section's phase bar, and the
 * phase at the head, named beside its colour.
 */
@Composable
private fun Transport(
    viewModel: BibleLottieGenViewModel,
    isPlaying: Boolean,
    seekValue: Float,
    onPlayPause: () -> Unit,
    onSeek: (Float) -> Unit,
) {
    val timeline = viewModel.timeline
    Row(
        modifier = Modifier.fillMaxWidth().height(54.dp).padding(horizontal = spacing16),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing12),
    ) {
        // The main generator's own transport key, so the two windows play from one control.
        PlayButton(isPlaying, onPlayPause)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing02)) {
            LottieSlider(
                value = seekValue,
                onValueChange = onSeek,
                valueRange = 0f..1f,
                contentDescription = Strings.previewSeek,
            )
            PhaseBar(viewModel.config)
        }
        val phase = BandPhase.at(timeline, seekValue)
        // As wide as the longest phase name, so the scrubber keeps one width as the name changes.
        val labelStyle = AppTheme.typography.captionSmallBold
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val labelWidth = remember(labelStyle, density) {
            with(density) {
                BandPhase.entries.maxOf { measurer.measure(it.label, labelStyle).size.width }.toDp()
            } + PHASE_DOT + PHASE_DOT_GAP
        }
        Row(
            modifier = Modifier.width(labelWidth),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PHASE_DOT_GAP, Alignment.End),
        ) {
            Box(Modifier.size(PHASE_DOT).background(phase.color, CircleShape))
            Text(phase.label, style = labelStyle, color = Tokens.LabelText, maxLines = 1)
        }
    }
}

private val PHASE_DOT = 8.dp
private val PHASE_DOT_GAP = spacing04
