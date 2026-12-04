package org.churchpresenter.presenter

import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo

/** A `.cube` colour table as an image the shader samples: [size] slices of [size] x [size] side by side. */
internal class CubeLut(val size: Int, val image: Image)

/** A parsed 3D `.cube` table: its [size] and `size`^3 RGB triples, red varying fastest. */
internal class CubeTable(val size: Int, val rgb: FloatArray)

private const val MIN_SIZE = 2
private const val MAX_SIZE = 65
private const val BYTE_MAX = 255f
private const val CHANNELS = 3
private const val RGBA = 4
private const val OPAQUE: Byte = -1

/**
 * Reads the text of an Adobe/Resolve `.cube` file. Only a 3D table over 0..1 is accepted; a 1D table,
 * a missing size or a wrong count of entries throws, since a half-read table would tint the wall.
 */
internal fun parseCubeTable(text: String): CubeTable {
    var size = 0
    val values = ArrayList<Float>()
    for (line in text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }) {
        val parts = line.split(Regex("\\s+"))
        when (parts[0]) {
            "LUT_3D_SIZE" -> size = parts[1].toInt()
            "LUT_1D_SIZE" -> error("A 1D table is not supported")
            "TITLE", "DOMAIN_MIN", "DOMAIN_MAX" -> Unit
            else -> if (parts.size == CHANNELS) parts.mapTo(values) { it.toFloat() }
        }
    }
    require(size in MIN_SIZE..MAX_SIZE) { "LUT_3D_SIZE is missing or out of range" }
    require(values.size == size * size * size * CHANNELS) { "Expected ${size * size * size} entries" }
    return CubeTable(size, values.toFloatArray())
}

/** [parseCubeTable] as an image the shader samples: the table's blue slices laid side by side. */
internal fun parseCubeLut(text: String): CubeLut {
    val table = parseCubeTable(text)
    val n = table.size
    val width = n * n
    val bytes = ByteArray(width * n * RGBA)
    for (b in 0 until n) {
        for (g in 0 until n) {
            for (r in 0 until n) {
                val from = ((b * n + g) * n + r) * CHANNELS
                writeTexel(table, bytes, from, (g * width + b * n + r) * RGBA)
            }
        }
    }
    val info = ImageInfo(width, n, ColorType.RGBA_8888, ColorAlphaType.OPAQUE)
    return CubeLut(n, Image.makeRaster(info, bytes, width * RGBA))
}

private fun writeTexel(table: CubeTable, bytes: ByteArray, from: Int, to: Int) {
    for (k in 0 until CHANNELS) bytes[to + k] = (table.rgb[from + k].coerceIn(0f, 1f) * BYTE_MAX).toInt().toByte()
    bytes[to + CHANNELS] = OPAQUE
}
