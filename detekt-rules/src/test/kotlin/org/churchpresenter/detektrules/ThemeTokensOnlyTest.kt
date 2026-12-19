package org.churchpresenter.detektrules

import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.test.lint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ThemeTokensOnlyTest {

    private fun messages(code: String) = ThemeTokensOnly().lint(code.trimIndent()).map { it.message }

    private fun assertReports(code: String, vararg expected: String) {
        val found = messages(code)
        assertEquals(expected.size, found.size, found.toString())
        expected.forEach { part -> assertTrue(found.any { part in it }, "$part not in $found") }
    }

    @Test
    fun `a material import is reported, an icon import is not`() {
        assertReports(
            """
            import androidx.compose.material3.MaterialTheme
            import androidx.compose.material.Text
            import androidx.compose.material.icons.Icons
            import androidx.compose.material.icons.filled.Add
            """,
            "androidx.compose.material3.MaterialTheme",
            "androidx.compose.material.Text",
        )
    }

    @Test
    fun `a named color and a written color are reported`() {
        assertReports(
            """
            val a = Color.Red
            val b = Color(0xFF102030)
            val c = Color(0.5f, 0.5f, 0.5f)
            """,
            "`Color.Red`",
            "`Color(0xFF102030)`",
            "`Color(0.5f, 0.5f, 0.5f)`",
        )
    }

    @Test
    fun `no color, a computed color and a parsed one are allowed`() {
        assertReports(
            """
            val a = Color.Transparent
            val b = Color.Unspecified
            val c = Color.hsl(hue, saturation, lightness)
            val d = Color(parsed)
            val e = theme.Color.Red
            """,
        )
    }

    @Test
    fun `a written corner shape is reported, the theme's role is not`() {
        assertReports(
            """
            val a = RoundedCornerShape(4.dp)
            val b = AppShape(4.dp)
            val c = AppShape(percent = 50)
            val d = AppTheme.shapes.card
            val e = DefaultAppShapes.card.top()
            val f = AppTheme.shapes.liveTool(size)
            """,
            "Name a shape",
            "Name a shape",
            "Name a shape",
        )
    }

    @Test
    fun `a canvas radius written in dp is reported, a token or a measured one is not`() {
        assertReports(
            """
            val a = CornerRadius(8.dp.toPx())
            val b = CornerRadius(radius, 1.5.dp.toPx())
            val c = CornerRadius(AppRadius.M.toPx())
            val d = CornerRadius(trackHeight / 2f)
            """,
            "`CornerRadius(8.dp.toPx())`",
            "`CornerRadius(radius, 1.5.dp.toPx())`",
        )
    }

    @Test
    fun `a text size written as an argument, a default or a size constant is reported`() {
        assertReports(
            """
            fun label(fontSize: TextUnit = 13.sp) = Text("a", fontSize = 11.5.sp)
            private val CAPTION_SIZE = 10.sp
            """,
            "`fontSize = 13.sp`",
            "`fontSize = 11.5.sp`",
            "`CAPTION_SIZE = 10.sp`",
        )
    }

    @Test
    fun `a size read from the theme or computed, and other spacing, are allowed`() {
        assertReports(
            """
            private val TRACKING = 0.9.sp
            private val SWATCH_SIZE = 22.dp
            fun label(fitted: Float, fontSize: TextUnit) {
                Text("a", fontSize = AppTheme.typography.caption.fontSize, lineHeight = 19.sp)
                Text("b", fontSize = fitted.sp, letterSpacing = 1.sp)
                Text("c", fontSize = fontSize)
            }
            """,
        )
    }

    @Test
    fun `a font family literal is reported, a chosen one is not`() {
        assertReports(
            """
            val a = TextStyle(fontFamily = FontFamily.Monospace)
            val b = TextStyle(fontFamily = AppTheme.typography.code.fontFamily)
            """,
            "`fontFamily = FontFamily.Monospace`",
        )
    }

    @Test
    fun `a declaration can say why it keeps its literal`() {
        assertReports(
            """
            @Suppress("ThemeTokensOnly")
            private val ART = Color(0xFF102030)
            """,
        )
    }

    @Test
    fun `the helpers read an import path and a number`() {
        assertTrue(isMaterialImport("androidx.compose.material3.Text"))
        assertFalse(isMaterialImport("androidx.compose.foundation.text.BasicText"))
        assertTrue(isNumber("0xFF000000"))
        assertFalse(isNumber("value"))
        assertFalse(isNumber(null))
    }

    @Test
    fun `the rule set holds the rule and is registered`() {
        val provider = ThemeTokensRuleSetProvider()

        assertEquals("theme-tokens", provider.ruleSetId)
        assertEquals(listOf("ThemeTokensOnly"), provider.instance(Config.empty).rules.map { (it as Rule).ruleId })
    }

    @Test
    fun `a radius literal held in a corner name is reported`() {
        assertReports(
            """
            val RING_CORNER = 12.dp
            fun draw(cornerRadius: Dp = 8.dp) = Unit
            val a = outline(cornerRadius = 6.dp)
            """,
            "`RING_CORNER = 12.dp`",
            "`cornerRadius = 8.dp`",
            "`cornerRadius = 6.dp`",
        )
    }

    @Test
    fun `a token in a corner name and a size that mentions corners are allowed`() {
        assertReports(
            """
            val RING_CORNER = AppRadius.L
            val CORNER_DROPDOWN_WIDTH = 118.dp
            val KNOB_RADIUS = 7.dp
            """,
        )
    }

    @Test
    fun `a declaration with no value and a size that is not a text size are allowed`() {
        assertReports(
            """
            class Look(val cornerRadius: Dp, val textSize: TextUnit) {
                val corner: Dp
                val labelSize: TextUnit
                val iconSize = 12.dp
            }
            """,
        )
    }
}
