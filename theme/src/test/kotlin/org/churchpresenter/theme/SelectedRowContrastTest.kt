package org.churchpresenter.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

class SelectedRowContrastTest {

    private val presets = ThemeMode.entries.filter { it != ThemeMode.CUSTOM }
        .associate { it.name to themeColorsFor(it) }

    private val customs = buildMap {
        for (dark in listOf(true, false)) for (hue in 0 until 360 step 15) for (saturation in listOf(0.25f, 1f)) {
            val accent = Color.hsl(hue.toFloat(), saturation, 0.5f)
            val scheme = customColorScheme(ThemeCustomization(accent = accent, dark = dark))
            val base = if (dark) ThemeMode.DARK else ThemeMode.LIGHT
            val name = "CUSTOM dark=$dark hue=$hue saturation=$saturation"
            put(name, ThemeColors(scheme, semanticColorsFor(base, scheme)))
        }
    }

    private fun contrast(a: Color, b: Color): Double {
        val la = a.luminance() + 0.05
        val lb = b.luminance() + 0.05
        return maxOf(la, lb) / minOf(la, lb)
    }

    /** A selected row on each card a list sits on, at rest and under the pointer. */
    private fun selectedRows(c: ThemeColors): List<Color> {
        val cards = listOf(c.surfaceContainer, if (c.isDark) c.surfaceContainer else c.surface)
        return cards.flatMap { card -> listOf(false, true).map { c.selectedFill(hovered = it).compositeOver(card) } }
    }

    private fun assertReads(themes: Map<String, ThemeColors>, ink: (ThemeColors) -> Color) {
        val failures = themes.mapNotNull { (name, colors) ->
            val worst = selectedRows(colors).minOf { contrast(ink(colors), it) }
            if (worst >= MIN_TEXT_CONTRAST) null else "$name is only %.2f:1".format(worst)
        }
        if (failures.isNotEmpty()) fail(failures.joinToString("\n", prefix = "\n"))
    }

    @Test
    fun `text on a selected row reads in every theme`() = assertReads(presets + customs) { it.onSurface }

    @Test
    fun `secondary text on a selected row reads in every theme`() =
        assertReads(presets + customs) { it.onSurfaceVariant }

    @Test
    fun `the accent on a selected row reads in every theme`() = assertReads(presets + customs) { it.selectedAccent }

    @Test
    fun `a selected row is the text color thinned, so it carries no accent`() {
        presets.forEach { (name, c) ->
            val fill = c.selectedFill()
            assertEquals(c.onSurface, fill.copy(alpha = 1f), name)
            assertTrue(c.selectedFill(hovered = true).alpha > fill.alpha, name)
        }
    }

    @Test
    fun `white on an overlay chip reads over a white picture`() {
        val c = themeColorsFor(ThemeMode.LIGHT)
        val chip = c.projector.copy(alpha = StateAlpha.OVERLAY_CHIP).compositeOver(Color.White)
        assertTrue(contrast(c.shine, chip) >= MIN_TEXT_CONTRAST)
    }

    private companion object {
        const val MIN_TEXT_CONTRAST = 4.5
    }
}
