@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.liveoutput.screenshot

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.churchpresenter.liveoutput.DeviceSizedContent
import org.churchpresenter.sharedui.screenshot.captureComponent
import kotlin.test.Test

/**
 * What the DeckLink output's off-screen panel lays out on a display scaled 2x: one dp to a device pixel,
 * from the top left, so a square in each corner stays in its corner and the text is not doubled.
 */
class DeckLinkFrameScreenshotTest {

    @Test
    fun `content on a scaled display is laid out at the device's size`() = captureComponent(SECTION, "device_sized") {
        Box(Modifier.size(WIDTH.dp, HEIGHT.dp)) {
            CompositionLocalProvider(LocalDensity provides Density(2f)) {
                DeviceSizedContent(WIDTH, HEIGHT) {
                    Box(Modifier.fillMaxSize().background(Color.Black)) {
                        listOf(
                            Alignment.TopStart to Color.Red,
                            Alignment.TopEnd to Color.Green,
                            Alignment.BottomStart to Color.Blue,
                            Alignment.BottomEnd to Color.Yellow,
                        ).forEach { (corner, color) ->
                            Box(Modifier.align(corner).size(CORNER.dp).background(color))
                        }
                        Text(
                            text = "24 sp on a 480 x 270 output",
                            modifier = Modifier.align(Alignment.Center),
                            color = Color.White,
                            fontSize = 24.sp,
                        )
                    }
                }
            }
        }
    }

    private companion object {
        const val SECTION = "deckLinkFrame"
        const val WIDTH = 480
        const val HEIGHT = 270
        const val CORNER = 24
    }
}
