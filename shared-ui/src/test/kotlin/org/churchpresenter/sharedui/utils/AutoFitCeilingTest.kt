package org.churchpresenter.sharedui.utils

import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import io.mockk.spyk
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class AutoFitCeilingTest {

    private val style = TextStyle(fontFamily = FontFamily.SansSerif)
    private val verse = "Amazing grace how sweet the sound that saved a wretch like me"

    private fun withMeasurer(block: (TextMeasurer) -> Unit) = runComposeUiTest {
        lateinit var resolver: FontFamily.Resolver
        setContent { resolver = LocalFontFamilyResolver.current }
        waitForIdle()
        block(TextMeasurer(resolver, Density(1f), LayoutDirection.Ltr))
    }

    /** The search over every size, whatever the ceiling, with the ceiling applied to its answer. */
    private fun TextMeasurer.wholeSearch(text: String, width: Int, height: Int, ceiling: Int): Int {
        var low = 8
        var high = 300
        while (high - low > 1) {
            val mid = (low + high) / 2
            val drawn = text.split("\n").sumOf { line ->
                measure(
                    text = line,
                    style = style.copy(fontSize = mid.sp),
                    constraints = Constraints(maxWidth = width),
                    density = Density(1f),
                ).size.height
            }
            if (drawn <= height) low = mid else high = mid
        }
        return (low - 1).coerceAtLeast(8).coerceAtMost(ceiling)
    }

    @Test
    fun `a ceiling gives the size the whole search would, cut to the ceiling`() = withMeasurer { measurer ->
        for (text in listOf("", "Grace", verse, List(6) { verse }.joinToString("\n"))) {
            for (ceiling in listOf(6, 8, 9, 35, 60, 298, 299, 400)) {
                for ((width, height) in listOf(120 to 20, 600 to 200, 1700 to 900, 600 to Int.MAX_VALUE)) {
                    val expected =
                        if (text.isEmpty()) minOf(8, ceiling) else measurer.wholeSearch(text, width, height, ceiling)
                    assertEquals(
                        expected,
                        calculateAutoFitFontSize(measurer, text, style, width, height, ceiling),
                        "${text.length} characters under $ceiling in ${width}x$height",
                    )
                }
            }
        }
    }

    @Test
    fun `every ceiling around the size that just fits gives that size or the ceiling`() = withMeasurer { measurer ->
        val fitted = calculateAutoFitFontSize(measurer, verse, style, 600, 200)
        assertTrue(fitted in 12..250, "the case needs room on both sides, got $fitted")
        for (ceiling in fitted - 3..fitted + 3) {
            assertEquals(
                minOf(fitted, ceiling),
                calculateAutoFitFontSize(measurer, verse, style, 600, 200, ceiling),
                "ceiling $ceiling",
            )
        }
    }

    @Test
    fun `text that fits at its ceiling is measured once a line`() = withMeasurer { measurer ->
        val counting = spyk(measurer)

        assertEquals(35, calculateAutoFitFontSize(counting, "Amazing grace\nHow sweet", style, 1700, 900, 35))

        verify(exactly = 2) {
            counting.measure(any<String>(), any(), any(), any(), any(), any(), any(), any(), any(), any())
        }
    }
}
