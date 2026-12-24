package org.churchpresenter.liveoutput

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.awt.Dimension
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.IntBuffer
import kotlin.math.ceil

/** Bytes in one Skia BGRA_8888 pixel. */
private const val BYTES_PER_PIXEL = 4

/** Where each channel of a packed ARGB pixel starts. */
private const val ALPHA_BIT = 24
private const val RED_BIT = 16
private const val GREEN_BIT = 8

/** Selects one 8-bit channel of a packed pixel. */
private const val CHANNEL_MASK = 0xFF

/**
 * A picture less than one part in this many larger than the device is cropped, not scaled. A fractional
 * display scale such as 1.75 cannot make a panel of exactly the device's size, only one a little larger.
 */
private const val CROP_PART = 100

/**
 * The size, in the display's logical units, of a panel drawing at least [width] x [height] pixels on a
 * display scaled by [scale].
 */
internal fun logicalSize(width: Int, height: Int, scale: Double): Dimension {
    val s = if (scale > 0) scale else 1.0
    return Dimension(ceil(width / s).toInt(), ceil(height / s).toInt())
}

/**
 * [content] laid out on exactly [width] x [height] pixels from the top left, one dp to a pixel, whatever
 * the display's scale: the same layout the output has on an unscaled display.
 */
@Composable
internal fun DeviceSizedContent(width: Int, height: Int, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalDensity provides Density(1f)) {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.requiredSize(width.dp, height.dp)) { content() }
        }
    }
}

/** The size of a Skia screenshot and the bytes between the starts of two of its rows. */
internal data class SkiaFrame(val width: Int, val height: Int, val rowBytes: Int)

/**
 * Converts a Skia BGRA_8888 screenshot into the [w] x [h] packed ARGB [pixels] the DeckLink bridge takes.
 *
 * A frame of that size, or less than 1% larger, is copied from its top left. A much larger one, as a
 * HiDPI display makes, is averaged down: each output pixel is the mean of the source pixels it covers, so
 * the picture is framed as on screen and not cut off. A smaller one is stretched by repeating its pixels.
 *
 * @param bytes the screenshot's pixel bytes, [SkiaFrame.rowBytes] per row
 * @param frame the screenshot's size and row stride
 */
internal fun skiaFrameToArgbPixels(bytes: ByteArray, frame: SkiaFrame, w: Int, h: Int, pixels: IntArray) {
    val srcW = frame.width
    val srcH = frame.height
    if (srcW <= 0 || srcH <= 0 || bytes.size < frame.rowBytes * (srcH - 1) + srcW * BYTES_PER_PIXEL) return
    // Four bytes b, g, r, a read as one little-endian int are already a packed ARGB value.
    val source = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer()
    val rowInts = frame.rowBytes / BYTES_PER_PIXEL
    if (isCroppable(srcW, w) && isCroppable(srcH, h)) {
        for (y in 0 until h) source.get(y * rowInts, pixels, y * w, w)
        return
    }
    val averager = ArgbBoxAverager(source, rowInts)
    val xStart = IntArray(w + 1) { (it.toLong() * srcW / w).toInt() }
    for (y in 0 until h) {
        val y0 = (y.toLong() * srcH / h).toInt()
        val y1 = maxOf(y0 + 1, ((y + 1).toLong() * srcH / h).toInt())
        for (x in 0 until w) {
            pixels[y * w + x] = averager.average(xStart[x], maxOf(xStart[x] + 1, xStart[x + 1]), y0, y1)
        }
    }
}

/** Whether [source] pixels are [target], or so few more that the extra ones can be dropped. */
private fun isCroppable(source: Int, target: Int): Boolean =
    source >= target && (source - target) * CROP_PART < target

/**
 * Averages boxes of a picture of packed ARGB pixels.
 *
 * @param rowInts pixels from the start of one row to the start of the next
 */
private class ArgbBoxAverager(private val source: IntBuffer, private val rowInts: Int) {
    /** The mean of the pixels in columns [x0, x1) and rows [y0, y1), as one packed ARGB int. */
    fun average(x0: Int, x1: Int, y0: Int, y1: Int): Int {
        var a = 0
        var r = 0
        var g = 0
        var b = 0
        for (sy in y0 until y1) {
            val row = sy * rowInts
            for (sx in x0 until x1) {
                val p = source.get(row + sx)
                a += p ushr ALPHA_BIT
                r += (p shr RED_BIT) and CHANNEL_MASK
                g += (p shr GREEN_BIT) and CHANNEL_MASK
                b += p and CHANNEL_MASK
            }
        }
        val n = (x1 - x0) * (y1 - y0)
        return ((a / n) shl ALPHA_BIT) or ((r / n) shl RED_BIT) or ((g / n) shl GREEN_BIT) or (b / n)
    }
}
