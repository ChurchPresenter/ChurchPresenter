package org.churchpresenter.presenter

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import org.churchpresenter.settings.DisplayRect
import org.churchpresenter.settings.ResolvedMerge
import org.churchpresenter.settings.TestPattern

private val BARS = listOf(
    Color.White,
    Color.Yellow,
    Color.Cyan,
    Color.Green,
    Color.Magenta,
    Color.Red,
    Color.Blue,
    Color.Black,
)
private const val GRID_UNITS = 100
private const val RULER_TEN = 10
private const val RULER_HUNDRED = 100
private const val BAR_SECONDS = 4000
private const val BAR_FRACTION = 0.02f
private const val DIAGONAL_ALPHA = 0.5f
private const val GREY = 0.5f
private const val DARK_GREY = 0.25f
private const val NUMBER_SHARE = 0.33f
private const val LONG_TICK = 0.04f
private const val SHORT_TICK = 0.015f
private const val LONG_SIDE_TICK = 0.02f
private const val SHORT_SIDE_TICK = 0.007f
private const val LABEL_SIZE = 14
private const val LABEL_GAP = 2f
private const val OUTLINE = 4f
private const val NUMBER_OUTLINE = 6f

/**
 * A calibration card the size of the merged picture, drawn in place of the content while a wall is
 * lined up. It goes through the same shader as the content, so what shows is what a viewer would see
 * of any picture: a straight line is straight on the screen only when the correction is right.
 */
@Composable
internal fun WallTestCard(merge: ResolvedMerge, output: String) {
    val measurer = rememberTextMeasurer()
    val progress = if (merge.testPattern == TestPattern.MOVING_BAR) {
        val t = rememberInfiniteTransition(label = "wall-test-bar")
        val v by t.animateFloat(
            0f,
            1f,
            infiniteRepeatable(tween(BAR_SECONDS, easing = LinearEasing), RepeatMode.Restart),
            label = "bar",
        )
        v
    } else {
        0f
    }
    Canvas(Modifier.fillMaxSize()) {
        val scale = size.width / merge.width
        when (merge.testPattern) {
            TestPattern.OFF -> Unit
            TestPattern.WHITE -> drawRect(Color.White)
            TestPattern.GREY -> drawRect(Color(GREY, GREY, GREY))
            TestPattern.BLACK -> drawRect(Color.Black)
            TestPattern.GRADIENT -> drawRect(Brush.horizontalGradient(listOf(Color.Black, Color.White)))
            TestPattern.COLOUR_BARS -> bars()
            TestPattern.GRID -> grid(merge, scale, output)
            TestPattern.TILE_NUMBERS -> tileNumbers(merge, scale, measurer)
            TestPattern.PIXEL_RULER -> ruler(merge, scale, measurer)
            TestPattern.MOVING_BAR -> movingBar(progress)
        }
    }
}

private fun DrawScope.bars() {
    val w = size.width / BARS.size
    BARS.forEachIndexed { i, c -> drawRect(c, Offset(i * w, 0f), Size(w, size.height)) }
}

private fun DrawScope.movingBar(progress: Float) {
    drawRect(Color.Black)
    val bar = size.width * BAR_FRACTION
    drawRect(Color.White, Offset((size.width - bar) * progress, 0f), Size(bar, size.height))
}

private fun DrawScope.outline(r: DisplayRect, scale: Float, color: Color, width: Float) {
    drawRect(
        color,
        Offset(r.x * scale, r.y * scale),
        Size(r.width * scale, r.height * scale),
        style = Stroke(width),
    )
}

private fun DrawScope.grid(merge: ResolvedMerge, scale: Float, output: String) {
    drawRect(Color.Black)
    val step = GRID_UNITS * scale
    var x = 0f
    while (x <= size.width) {
        drawLine(Color.DarkGray, Offset(x, 0f), Offset(x, size.height), 1f)
        x += step
    }
    var y = 0f
    while (y <= size.height) {
        drawLine(Color.DarkGray, Offset(0f, y), Offset(size.width, y), 1f)
        y += step
    }
    merge.tiles.forEach { (key, r) ->
        outline(r, scale, if (key == output) Color.Yellow else Color.Cyan, OUTLINE)
        val tl = Offset(r.x * scale, r.y * scale)
        val br = Offset(r.right * scale, r.bottom * scale)
        drawLine(Color.White.copy(alpha = DIAGONAL_ALPHA), tl, br, 2f)
        drawLine(Color.White.copy(alpha = DIAGONAL_ALPHA), Offset(br.x, tl.y), Offset(tl.x, br.y), 2f)
    }
}

private fun DrawScope.tileNumbers(merge: ResolvedMerge, scale: Float, measurer: TextMeasurer) {
    drawRect(Color(DARK_GREY, DARK_GREY, DARK_GREY))
    merge.tiles.entries.forEachIndexed { i, (_, r) ->
        outline(r, scale, Color.White, NUMBER_OUTLINE)
        val px = (minOf(r.width, r.height) * scale * NUMBER_SHARE).coerceAtLeast(1f)
        val style = TextStyle(color = Color.White, fontSize = px.toSp())
        val text = measurer.measure("${i + 1}", style)
        drawText(
            text,
            topLeft = Offset(
                (r.x + r.width / 2f) * scale - text.size.width / 2f,
                (r.y + r.height / 2f) * scale - text.size.height / 2f,
            ),
        )
    }
}

private fun DrawScope.ruler(merge: ResolvedMerge, scale: Float, measurer: TextMeasurer) {
    drawRect(Color.Black)
    for (u in 0..merge.width step RULER_TEN) {
        val long = u % RULER_HUNDRED == 0
        val h = if (long) size.height * LONG_TICK else size.height * SHORT_TICK
        drawLine(Color.White, Offset(u * scale, 0f), Offset(u * scale, h), 1f)
        drawLine(Color.White, Offset(u * scale, size.height), Offset(u * scale, size.height - h), 1f)
        if (long && u % (RULER_HUNDRED * 2) == 0) {
            val label = measurer.measure("$u", TextStyle(color = Color.White, fontSize = LABEL_SIZE.sp))
            drawText(label, topLeft = Offset(u * scale + LABEL_GAP, h))
        }
    }
    for (v in 0..merge.height step RULER_TEN) {
        val long = v % RULER_HUNDRED == 0
        val w = if (long) size.width * LONG_SIDE_TICK else size.width * SHORT_SIDE_TICK
        drawLine(Color.White, Offset(0f, v * scale), Offset(w, v * scale), 1f)
        drawLine(Color.White, Offset(size.width, v * scale), Offset(size.width - w, v * scale), 1f)
    }
}
