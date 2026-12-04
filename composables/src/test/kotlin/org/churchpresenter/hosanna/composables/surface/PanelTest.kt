@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.hosanna.composables.surface

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.testing.HosannaSurface
import org.churchpresenter.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class PanelTest {

    @Test
    fun `content takes the ink that suits the fill, or the one given`() = runComposeUiTest {
        var onAccent = Color.Unspecified
        var expected = Color.Unspecified
        var given = Color.Unspecified
        setContent {
            HosannaSurface {
                expected = AppTheme.colors.onPrimary
                Panel(color = AppTheme.colors.primary) { onAccent = LocalContentColor.current }
                Panel(contentColor = Color.Magenta) { given = LocalContentColor.current }
            }
        }
        waitForIdle()
        assertEquals(expected, onAccent)
        assertEquals(Color.Magenta, given)
    }

    @Test
    fun `elevation tints a surface-filled panel and leaves any other fill alone`() = runComposeUiTest {
        setContent {
            HosannaSurface(dark = true) {
                Column {
                    Panel(Modifier.testTag("flat")) { Box(Modifier.size(20.dp)) }
                    Panel(Modifier.testTag("raised"), tonalElevation = 6.dp) { Box(Modifier.size(20.dp)) }
                    Panel(Modifier.testTag("red"), color = Color.Red, tonalElevation = 6.dp, shadowElevation = 4.dp) {
                        Box(Modifier.size(20.dp))
                    }
                }
            }
        }
        fun middle(tag: String) = onNodeWithTag(tag).captureToImage().toPixelMap().let { map ->
            map[map.width / 2, map.height / 2]
        }
        assertNotEquals(middle("flat"), middle("raised"))
        assertEquals(Color.Red, middle("red"))
    }

    @Test
    fun `a border runs round the edge`() = runComposeUiTest {
        setContent {
            HosannaSurface {
                Panel(Modifier.testTag("edged"), border = BorderStroke(2.dp, Color.Red)) { Box(Modifier.size(20.dp)) }
            }
        }
        assertEquals(Color.Red, onNodeWithTag("edged").captureToImage().toPixelMap()[0, 10])
    }

    @Test
    fun `nothing behind a panel can be pressed through it`() = runComposeUiTest {
        var behind = 0
        setContent {
            HosannaSurface {
                Box(Modifier.testTag("stack")) {
                    Box(Modifier.size(40.dp).clickable { behind++ })
                    Panel(Modifier.size(40.dp)) {}
                }
            }
        }
        onNodeWithTag("stack").performMouseInput { click() }
        waitForIdle()
        assertEquals(0, behind)
    }

    @Test
    fun `a pressable panel is pressed, with or without a border`() = runComposeUiTest {
        var plain = 0
        var edged = 0
        setContent {
            HosannaSurface {
                Column {
                    Panel(onClick = { plain++ }, modifier = Modifier.testTag("plain")) { Box(Modifier.size(20.dp)) }
                    Panel(
                        onClick = { edged++ },
                        modifier = Modifier.testTag("edged"),
                        border = BorderStroke(1.dp, Color.Red),
                    ) { Box(Modifier.size(20.dp)) }
                }
            }
        }
        onNodeWithTag("plain").performClick()
        onNodeWithTag("edged").performClick()
        waitForIdle()
        assertEquals(1 to 1, plain to edged)
    }
}
