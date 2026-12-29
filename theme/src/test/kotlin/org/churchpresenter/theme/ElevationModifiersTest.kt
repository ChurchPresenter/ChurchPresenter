@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.theme

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertTrue

class ElevationModifiersTest {

    private val size = Modifier.size(40.dp)

    @Test
    fun `every surface draws at rest and under the pointer, in a light and a dark theme`() {
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { mode ->
            runComposeUiTest {
                setContent {
                    ChurchPresenterTheme(themeMode = mode) {
                        val palette = elevationPalette()
                        val shape = DefaultAppShapes.control
                        val surfaces = listOf(
                            Modifier.raised(shape, palette.key, palette),
                            Modifier.raised(shape, palette.accent, palette, pressed = true),
                            Modifier.raised(shape, palette.key, palette, hovered = true, ring = Color.Red),
                            Modifier.raised(shape, palette.danger, palette, hovered = true, moves = false),
                            Modifier.raisedHover(shape, palette.key, palette),
                            Modifier.flatDisabled(shape, palette),
                            Modifier.sunken(shape, palette),
                            Modifier.sunken(shape, palette, fill = Color.Green, rim = Color.Red),
                            Modifier.hoverOutline(shape),
                            Modifier.hoverTint(shape),
                            Modifier.dropdownField(shape),
                            Modifier.dropdownField(shape, open = true),
                        )
                        Column {
                            surfaces.forEachIndexed { index, surface ->
                                Box(size.testTag("surface$index").then(surface).clickable {})
                            }
                        }
                    }
                }
                repeat(SURFACES) { index ->
                    onNodeWithTag("surface$index").performMouseInput { moveTo(center) }
                    waitForIdle()
                    assertTrue(onNodeWithTag("surface$index").captureToImage().width > 0)
                }
            }
        }
    }

    private companion object {
        const val SURFACES = 12
    }
}
