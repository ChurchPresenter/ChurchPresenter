@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.liveoutput

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import java.awt.Dimension
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

/**
 * What the DeckLink output sends when the layer's screenshot is not the device's size.
 *
 * On a HiDPI (Retina) display the off-screen layer is drawn at twice its size, so the screenshot of a
 * 1920x1080 output is 3840x2160. Reading only the first 1920 x 1080 pixels of it shows a zoomed,
 * cropped corner on the SDI output while the operator's screen looks right.
 */
class DeckLinkFrameScaleTest {

    private fun argb(a: Int, r: Int, g: Int, b: Int) = (a shl 24) or (r shl 16) or (g shl 8) or b

    /** A [width] x [height] BGRA frame, [rowPadding] spare bytes after each row, [pixel] giving each pixel's ARGB. */
    private fun frame(
        width: Int,
        height: Int,
        rowPadding: Int = 0,
        pixel: (Int, Int) -> Int,
    ): Pair<ByteArray, SkiaFrame> {
        val rowBytes = width * 4 + rowPadding
        val bytes = ByteArray(rowBytes * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val p = pixel(x, y)
                val off = y * rowBytes + x * 4
                bytes[off] = p.toByte()
                bytes[off + 1] = (p shr 8).toByte()
                bytes[off + 2] = (p shr 16).toByte()
                bytes[off + 3] = (p shr 24).toByte()
            }
        }
        return bytes to SkiaFrame(width, height, rowBytes)
    }

    private fun convert(source: Pair<ByteArray, SkiaFrame>, w: Int, h: Int, start: Int = 0): IntArray =
        IntArray(w * h) { start }.also { skiaFrameToArgbPixels(source.first, source.second, w, h, it) }

    @Test
    fun `a frame of the device's size is converted pixel for pixel`() {
        val source = frame(3, 2) { x, y -> argb(255, x * 40, y * 90, 7) }

        val out = convert(source, 3, 2)

        val expected = intArrayOf(
            argb(255, 0, 0, 7),
            argb(255, 40, 0, 7),
            argb(255, 80, 0, 7),
            argb(255, 0, 90, 7),
            argb(255, 40, 90, 7),
            argb(255, 80, 90, 7),
        )
        assertContentEquals(expected, out)
    }

    @Test
    fun `a double size frame shows the whole picture, not its top left quarter`() {
        // Left half red, right half blue, at 4x2 -- the device is 2x1.
        val source = frame(4, 2) { x, _ -> if (x < 2) argb(255, 255, 0, 0) else argb(255, 0, 0, 255) }

        val out = convert(source, 2, 1)

        assertContentEquals(intArrayOf(argb(255, 255, 0, 0), argb(255, 0, 0, 255)), out)
    }

    @Test
    fun `each output pixel is the mean of the source pixels it covers`() {
        val source = frame(2, 2) { x, y -> argb(255, if (x == 0 && y == 0) 200 else 0, 100, 0) }

        val out = convert(source, 1, 1)

        assertEquals(argb(255, 50, 100, 0), out.single())
    }

    @Test
    fun `alpha is averaged with the colour`() {
        val source = frame(2, 1) { x, _ -> if (x == 0) argb(255, 100, 100, 100) else argb(0, 0, 0, 0) }

        val out = convert(source, 1, 1)

        assertEquals(argb(127, 50, 50, 50), out.single())
    }

    @Test
    fun `row padding in the source is skipped, not read as pixels`() {
        // Every pixel is white; the padding bytes are 0x7F and would darken any output they leaked into.
        val (bytes, info) = frame(4, 2, rowPadding = 8) { _, _ -> argb(255, 255, 255, 255) }
        for (y in 0 until 2) {
            for (i in 0 until 8) bytes[y * info.rowBytes + 16 + i] = 0x7F
        }

        val out = convert(bytes to info, 2, 1)

        assertContentEquals(intArrayOf(argb(255, 255, 255, 255), argb(255, 255, 255, 255)), out)
    }

    @Test
    fun `a frame of the right width and height but padded rows is read by its stride`() {
        val (bytes, info) = frame(2, 2, rowPadding = 4) { x, y -> argb(255, x * 100, y * 100, 0) }

        val out = convert(bytes to info, 2, 2)

        val expected = intArrayOf(
            argb(255, 0, 0, 0),
            argb(255, 100, 0, 0),
            argb(255, 0, 100, 0),
            argb(255, 100, 100, 0),
        )
        assertContentEquals(expected, out)
    }

    @Test
    fun `a size that is not a whole multiple still covers every source pixel`() {
        // 3x1 down to 2x1: the first output takes the first source pixel, the second takes the other two.
        val source = frame(3, 1) { x, _ -> argb(255, listOf(30, 60, 120)[x], 0, 0) }

        val out = convert(source, 2, 1)

        assertEquals(argb(255, 30, 0, 0), out[0])
        assertEquals(argb(255, 90, 0, 0), out[1])
    }

    @Test
    fun `a smaller frame is stretched to fill the output`() {
        val source = frame(1, 1) { _, _ -> argb(255, 9, 8, 7) }

        val out = convert(source, 2, 2)

        assertContentEquals(IntArray(4) { argb(255, 9, 8, 7) }, out)
    }

    @Test
    fun `bytes too short for the frame leave the previous picture alone`() {
        val out = IntArray(4) { 0x12345678 }

        skiaFrameToArgbPixels(ByteArray(8), SkiaFrame(4, 2, 16), 2, 2, out)

        assertContentEquals(IntArray(4) { 0x12345678 }, out)
    }

    @Test
    fun `an empty frame leaves the previous picture alone`() {
        val out = IntArray(2) { 0x01020304 }

        skiaFrameToArgbPixels(ByteArray(0), SkiaFrame(0, 0, 0), 2, 1, out)

        assertContentEquals(IntArray(2) { 0x01020304 }, out)
    }

    @Test
    fun `a frame a few pixels larger is cropped from its top left, not scaled`() {
        // What a 1.75 display scale makes: a panel cannot be exactly the device's size.
        val source = frame(201, 201) { x, y -> argb(255, x, y, 0) }

        val out = convert(source, 200, 200)

        assertContentEquals(IntArray(200 * 200) { argb(255, it % 200, it / 200, 0) }, out)
    }

    @Test
    fun `the panel is the device's size divided by the display scale, rounded up`() {
        assertEquals(Dimension(1920, 1080), logicalSize(1920, 1080, 1.0))
        assertEquals(Dimension(960, 540), logicalSize(1920, 1080, 2.0))
        assertEquals(Dimension(1098, 618), logicalSize(1920, 1080, 1.75))
        assertEquals(Dimension(1920, 1080), logicalSize(1920, 1080, 0.0))
    }

    @Test
    fun `the content is laid out on the device's pixels whatever the display's density`() = runComposeUiTest {
        var density = 0f
        var size = IntSize.Zero
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f)) {
                DeviceSizedContent(320, 180) {
                    density = LocalDensity.current.density
                    Box(Modifier.fillMaxSize().onSizeChanged { size = it })
                }
            }
        }
        waitForIdle()

        assertEquals(1f, density)
        assertEquals(IntSize(320, 180), size)
    }
}
