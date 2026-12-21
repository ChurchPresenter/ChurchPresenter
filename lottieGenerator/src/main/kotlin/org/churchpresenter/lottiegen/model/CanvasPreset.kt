package org.churchpresenter.lottiegen.model

import org.churchpresenter.lottiegen.ui.Strings
import kotlin.math.abs

data class CanvasPreset(val label: String, val width: Int, val height: Int)

val CANVAS_PRESETS = listOf(
    CanvasPreset("16:9", 1920, 1080),
    CanvasPreset("4:3", 1440, 1080),
    CanvasPreset("16:10", 1728, 1080),
    CanvasPreset("21:9", 2560, 1080),
    CanvasPreset("1:1", 1080, 1080),
    CanvasPreset("9:16", 1080, 1920),
)

/** How far two shapes may differ and still count as one: 1920×1080 and 1366×768 are both 16:9. */
private const val ASPECT_TOLERANCE = 0.01f

/** The preset of the same shape as [width] × [height], at any size; -1 when none is. */
fun canvasPresetIndex(width: Int, height: Int): Int {
    if (width <= 0 || height <= 0) return -1
    val aspect = width.toFloat() / height
    return CANVAS_PRESETS.indexOfFirst { abs(it.width.toFloat() / it.height - aspect) < ASPECT_TOLERANCE }
}

/**
 * The canvas a new lower third starts on: the screen's own size when its shape is one of the
 * presets, else the first preset, 16:9.
 */
fun startingCanvas(width: Int?, height: Int?): Pair<Int, Int> {
    val default = CANVAS_PRESETS.first()
    return if (width != null && height != null && canvasPresetIndex(width, height) >= 0) {
        width to height
    } else {
        default.width to default.height
    }
}

data class TimingPreset(val labelKey: String, val animDuration: Float, val holdDuration: Float) {
    val label: String get() = when (labelKey) {
        "fast" -> Strings.timingFast
        "medium" -> Strings.timingMedium
        "slow" -> Strings.timingSlow
        else -> labelKey
    }
}

val TIMING_PRESETS = listOf(
    TimingPreset("fast", 2f, 2f),
    TimingPreset("medium", 4f, 3f),
    TimingPreset("slow", 6f, 5f),
)
