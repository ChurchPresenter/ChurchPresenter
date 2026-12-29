package org.churchpresenter.slides.presenter

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.churchpresenter.settings.ColorKey
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/** A slide over a background: what it paints itself, and the color of it that is left out (#1264). */
@OptIn(ExperimentalTestApi::class)
class SlideGroundTest {

    private val under = Color(0xFF336699)
    private val key = ColorKey(keyEnabled = true)
    private val keyed = SlideGround(behind = Color.Transparent, key = key)

    private fun drawn(until: () -> Boolean = { true }, content: @Composable () -> Unit): Color {
        var middle = Color.Unspecified
        runComposeUiTest {
            setContent {
                Box(Modifier.size(64.dp, 36.dp).background(under).testTag(TAG)) { content() }
            }
            waitUntil(timeoutMillis = KEYED_TIMEOUT_MS) { until() }
            waitForIdle()
            val pixels = onNodeWithTag(TAG).captureToImage().toPixelMap()
            middle = pixels[pixels.width / 2, pixels.height / 2]
        }
        return middle
    }

    private fun assertColor(expected: Color, actual: Color, what: String) {
        val close = abs(expected.red - actual.red) < TOLERANCE &&
            abs(expected.green - actual.green) < TOLERANCE &&
            abs(expected.blue - actual.blue) < TOLERANCE
        assertTrue(close, "$what: expected $expected, drew $actual")
    }

    private fun fill(color: Color, key: ColorKey?) =
        drawn { Box(Modifier.fillMaxSize().colorKey(key).background(color)) }

    @Test
    fun `the key color is gone and the background shows`() = assertColor(under, fill(Color.Black, key), "black")

    @Test
    fun `a shade within the threshold goes with it`() =
        assertColor(under, fill(Color(0xFF080808), key), "nearly black")

    @Test
    fun `a color well away from it is untouched`() =
        assertColor(Color(0xFFCC8822), fill(Color(0xFFCC8822), key), "orange")

    @Test
    fun `a shade in the soft edge is part background, with the key color taken out`() {
        // Half way through the softness: alpha 0.5, and the grey left once black is taken out of it.
        val grey = Color(0.175f, 0.175f, 0.175f)
        val expected = Color(
            red = 0.175f + under.red / 2,
            green = 0.175f + under.green / 2,
            blue = 0.175f + under.blue / 2,
        )
        assertColor(expected, fill(grey, key), "dark grey")
    }

    @Test
    fun `any color can be the one`() {
        val green = key.copy(keyColor = "#00FF00")
        assertColor(under, fill(Color.Green, green), "green")
        assertColor(Color.Black, fill(Color.Black, green), "black, with green keyed")
    }

    @Test
    fun `no key draws everything`() = assertColor(Color.Black, fill(Color.Black, null), "black, unkeyed")

    @Test
    fun `a slide is black behind unless told otherwise`() =
        assertColor(Color.Black, drawn { PresentationPresenter(frame = null, slide = null) }, "no slide")

    @Test
    fun `a black slide over a background lets it through`() {
        val black = solidColorBitmap(16, 9, Color.Black)
        assertColor(under, drawn { PresentationPresenter(frame = null, slide = black, ground = keyed) }, "keyed")
        assertColor(
            Color.Black,
            drawn { PresentationPresenter(frame = null, slide = black, ground = keyed.copy(key = null)) },
            "not keyed",
        )
    }

    @Test
    fun `once worked out, the keyed slide is drawn instead and looks the same`() {
        val black = solidColorBitmap(16, 9, Color.Black)
        assertColor(
            under,
            drawn(until = { ready(black) }) { PresentationPresenter(null, black, ground = keyed) },
            "black",
        )
        val orange = solidColorBitmap(16, 9, Color(0xFFCC8822))
        assertColor(
            Color(0xFFCC8822),
            drawn(until = { ready(orange) }) { PresentationPresenter(null, orange, ground = keyed) },
            "orange",
        )
    }

    @Test
    fun `an animated slide is keyed while it moves and once it settles`() {
        fun frame(color: Color) = presentationFrame(listOf(placedLayer(color, 160, 90)), 160, 90)
        val moving = frame(Color.Black)
        assertColor(under, drawn { PresentationPresenter(moving, null, ground = keyed) }, "as drawn")
        val settled = frame(Color.Black)
        assertColor(
            under,
            drawn(until = { ready(settled) }) { PresentationPresenter(settled, null, ground = keyed) },
            "settled",
        )
        val orange = frame(Color(0xFFCC8822))
        assertColor(
            Color(0xFFCC8822),
            drawn(until = { ready(orange) }) { PresentationPresenter(orange, null, ground = keyed) },
            "settled, in another color",
        )
    }

    private fun ready(source: Any) = KeyedImages.shared.ready(source, key) != null

    @Test
    fun `a blanked slide is black whatever is behind it`() {
        val white = solidColorBitmap(16, 9, Color.White)
        assertColor(
            Color.Black,
            drawn { PresentationPresenter(frame = null, slide = white, frozen = true, ground = keyed) },
            "blanked",
        )
    }

    private companion object {
        const val TAG = "ground"
        const val KEYED_TIMEOUT_MS = 5_000L
        const val TOLERANCE = 0.03f
    }
}
