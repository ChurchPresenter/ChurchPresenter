package org.churchpresenter.presenter

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.churchpresenter.diagnostics.Log
import org.churchpresenter.settings.DisplayRect
import org.churchpresenter.settings.ResolvedMerge
import org.churchpresenter.settings.TestPattern
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.Shader
import org.jetbrains.skia.Surface
import java.io.File
import kotlin.math.roundToInt

/**
 * Draws a corrected wall's tile, or -- for the host of a merge of real displays, with
 * [wholeDesktop] -- every real display of it in the one window across them. The picture is laid out
 * once at the surface's pixel scale, and [WALL_SKSL] turns it into what each tile's output draws.
 *
 * A wall the shader cannot draw (an old graphics stack that refuses it) draws as a plain merge, so a
 * correction that cannot run never blanks the projector.
 */
@Composable
fun WallSurface(
    merge: ResolvedMerge,
    output: String,
    wholeDesktop: Boolean,
    content: @Composable BoxScope.() -> Unit,
) {
    val desktop = merge.desktop
    val specs = remember(merge, output, wholeDesktop) { wallSpecs(merge, output, wholeDesktop) }
    val lutName = remember(merge) { lutPathOf(merge) }
    val lut = rememberCubeLut(lutName)
    val own = merge.dests[output] ?: DisplayRect(0, 0, merge.width, merge.height)
    val surface = if (wholeDesktop && desktop != null) desktop else own
    val holder = remember(specs, lut) { WallEffectHolder(specs, surface.width, lut) }
    CompositionLocalProvider(LocalInMergedTile provides true) {
        // Black underneath, so a faded edge shows as dark and not as whatever the window is made of --
        // except on a keyed output, whose transparency is the point.
        val base = if (LocalTransparentBlanking.current) Modifier else Modifier.background(Color.Black)
        Box(Modifier.fillMaxSize().then(base).graphicsLayer { renderEffect = holder.effectFor(size) }) {
            Box(
                Modifier.layout { measurable, constraints ->
                    val w = if (constraints.hasBoundedWidth) constraints.maxWidth else surface.width
                    val h = if (constraints.hasBoundedHeight) constraints.maxHeight else surface.height
                    val scale = w / surface.width.toFloat()
                    val pictureW = (merge.width * scale).roundToInt().coerceAtLeast(1)
                    val pictureH = (merge.height * scale).roundToInt().coerceAtLeast(1)
                    val placeable = measurable.measure(Constraints.fixed(pictureW, pictureH))
                    layout(w, h) { placeable.place(0, 0) }
                },
            ) {
                if (merge.testPattern != TestPattern.OFF) WallTestCard(merge, output) else content()
            }
        }
    }
}

/** The colour table the wall uses: the first one any tile names. */
private fun lutPathOf(merge: ResolvedMerge): String =
    merge.draws.values.map { it.correction.colour.lut }.firstOrNull { it.isNotEmpty() }.orEmpty()

/** The tiles one surface draws: its own, or every real display's when it is the window across them. */
internal fun wallSpecs(merge: ResolvedMerge, output: String, wholeDesktop: Boolean): List<WallTileSpec> {
    val keys = if (wholeDesktop && merge.windowHost == output) merge.desktopMembers else listOf(output)
    return keys.mapNotNull { key ->
        val draw = merge.draws[key] ?: return@mapNotNull null
        val dest = merge.dests[key] ?: return@mapNotNull null
        val source = merge.tiles[key] ?: return@mapNotNull null
        WallTileSpec(dest, source, draw)
    }
}

/**
 * The render effect for a surface, rebuilt only when the surface changes size, which is when its
 * pixel scale does. Null -- no effect -- when the shader is unavailable.
 */
internal class WallEffectHolder(
    private val specs: List<WallTileSpec>,
    private val logicalWidth: Int,
    private val lut: CubeLut?,
) {
    private var lastWidth = -1f
    private var last: RenderEffect? = null

    fun effectFor(size: Size): RenderEffect? {
        if (size.width <= 0f || specs.isEmpty()) return null
        if (size.width == lastWidth) return last
        lastWidth = size.width
        last = build(size.width / logicalWidth)
        return last
    }

    private fun build(scale: Float): RenderEffect? {
        val effect = wallEffect ?: return null
        return runCatching {
            val data = WallPassData(specs, scale, lut?.size ?: 0)
            val builder = RuntimeShaderBuilder(effect)
            builder.uniform("count", data.count)
            builder.uniform("lutSize", (lut?.size ?: 0).toFloat())
            builder.uniform("dst", data.dst.data)
            builder.uniform("src", data.src.data)
            builder.uniform("hx", data.hx.data)
            builder.uniform("hy", data.hy.data)
            builder.uniform("hz", data.hz.data)
            builder.uniform("meshInfo", data.meshInfo.data)
            builder.uniform("meshNodes", data.meshNodes.data)
            builder.uniform("edgePx", data.edgePx.data)
            builder.uniform("edgeH", data.edgeH.data)
            builder.uniform("edgeV", data.edgeV.data)
            builder.uniform("colA", data.colA.data)
            builder.uniform("colB", data.colB.data)
            builder.uniform("maskInfo", data.maskInfo.data)
            builder.uniform("maskPts", data.maskPts.data)
            builder.child("lut", lut?.image?.makeShader() ?: noLutShader)
            ImageFilter.makeRuntimeShader(builder, "content", null).asComposeRenderEffect()
        }.onFailure {
            Log.warn("WallSurface", "Wall correction shader could not be applied: ${it.message}")
        }.getOrNull()
    }
}

/**
 * The shader bound to `lut` when no table is loaded. It must be a real image: Skia drops the whole
 * draw of an effect whose child is an empty shader.
 */
private val noLutShader: Shader by lazy {
    Surface.makeRasterN32Premul(1, 1).makeImageSnapshot().makeShader()
}

/**
 * The `.cube` file at [path] as a LUT, read off the event thread; null while it loads, when [path] is
 * empty, or when the file is not a usable 3D table.
 */
@Composable
internal fun rememberCubeLut(path: String): CubeLut? {
    var lut by remember(path) { mutableStateOf<CubeLut?>(null) }
    LaunchedEffect(path) {
        lut = if (path.isEmpty()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching { parseCubeLut(File(path).readText()) }
                    .onFailure { Log.warn("WallSurface", "Colour table $path could not be read: ${it.message}") }
                    .getOrNull()
            }
        }
    }
    return lut
}
