package org.churchpresenter.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What is drawn on the "live" color, and the live color a custom theme works out for itself. */
@OptIn(ExperimentalTestApi::class)
class LiveColorsTest {

    @Test
    fun `text on the live color is black on a light one and white on a dark one`() = runComposeUiTest {
        val seen = mutableMapOf<Color, Color>()
        setContent {
            listOf(Color.Yellow, Color.Blue).forEach { live ->
                CompositionLocalProvider(LocalLiveColor provides live) { seen[live] = MaterialTheme.onLiveColor }
            }
        }
        waitForIdle()
        assertEquals(mapOf(Color.Yellow to Color.Black, Color.Blue to Color.White), seen)
    }

    @Test
    fun `a custom theme's live color is lighter on a dark ground than on a light one`() {
        fun lightness(dark: Boolean) =
            Hsl.of(liveColorFor(ThemeMode.CUSTOM, custom = ThemeCustomization(dark = dark))).lightness
        assertTrue(lightness(dark = true) > lightness(dark = false))
    }
}
