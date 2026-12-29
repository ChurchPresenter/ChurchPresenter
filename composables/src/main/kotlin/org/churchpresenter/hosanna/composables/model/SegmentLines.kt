package org.churchpresenter.hosanna.composables.model

/** How many of [widths], in order, go on each line so that no line with its [gap]s passes [available]. */
internal fun segmentLines(widths: List<Int>, gap: Int, available: Int): List<Int> {
    val lines = mutableListOf<Int>()
    var count = 0
    var used = 0
    widths.forEach { width ->
        if (count > 0 && used + gap + width > available) {
            lines += count
            count = 0
            used = 0
        }
        used += if (count == 0) width else gap + width
        count++
    }
    if (count > 0) lines += count
    return lines
}
