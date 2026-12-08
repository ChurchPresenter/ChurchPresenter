package org.churchpresenter.presenter

import org.churchpresenter.lottiegen.lottie.ShapedLines

/*
 * The band's measure of text the player draws as whole lines (see `TextShaping`): the band wraps by
 * shaped widths, and the player justifies the lines itself.
 */

/**
 * How wide a run of a line is at [scale] of the base size, for the second voice's cut: shaped
 * when the player draws whole lines, and otherwise each character's [advanceAtBase] summed.
 */
internal fun voiceRunWidth(
    shaped: ShapedLines?,
    text: String,
    scale: Float,
    advanceAtBase: (Char) -> Float,
): (String) -> Float {
    if (shaped != null) return { run -> shaped.width(run) * scale }
    val advances = text.toSet().associateWith { c -> advanceAtBase(c) * scale }
    return { run -> run.sumOf { (advances[it] ?: 0f).toDouble() }.toFloat() }
}
