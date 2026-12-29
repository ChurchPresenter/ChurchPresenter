package org.churchpresenter.slides.presenter

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.churchpresenter.diagnostics.Log
import org.churchpresenter.settings.ColorKey
import org.churchpresenter.sharedui.utils.Utils.parseHexColor
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.Paint
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.Surface

/**
 * What a picture or slide is drawn on: [behind] fills the output around and under it -- black unless
 * a background is drawn below -- and [key], when set, is the color of it that is left out.
 */
data class SlideGround(val behind: Color = Color.Black, val key: ColorKey? = null)

private const val PERCENT = 100f

/**
 * Alpha from how far a pixel is from the key color, by its furthest channel. What is left of the key
 * color in a partly transparent pixel is taken out, so an edge does not keep a rim of it.
 */
private const val COLOR_KEY_SKSL = """
uniform shader content;
uniform float3 keyColor;
uniform float threshold;
uniform float softness;

half4 main(float2 xy) {
    half4 c = content.eval(xy);
    if (c.a <= 0.0) return c;
    float3 rgb = float3(c.rgb) / float(c.a);
    float3 away = abs(rgb - keyColor);
    float distance = max(away.r, max(away.g, away.b));
    float keep = clamp((distance - threshold) / max(softness, 0.001), 0.0, 1.0);
    float3 left = clamp((rgb - (1.0 - keep) * keyColor) / max(keep, 0.001), 0.0, 1.0);
    float alpha = keep * float(c.a);
    return half4(half3(left * alpha), half(alpha));
}
"""

/** The compiled shader, or null when this machine's Skia refused it -- then slides draw unkeyed. */
private val colorKeyEffect: RuntimeEffect? by lazy {
    runCatching { RuntimeEffect.makeForShader(COLOR_KEY_SKSL) }
        .onFailure { Log.warn("SlideGround", "Color key shader could not be compiled: ${it.message}") }
        .getOrNull()
}

private fun filterFor(key: ColorKey): ImageFilter? {
    val effect = colorKeyEffect ?: return null
    return runCatching {
        val color = parseHexColor(key.keyColor)
        val builder = RuntimeShaderBuilder(effect)
        builder.uniform("keyColor", color.red, color.green, color.blue)
        builder.uniform("threshold", key.keyThreshold / PERCENT)
        builder.uniform("softness", key.keySoftness / PERCENT)
        ImageFilter.makeRuntimeShader(builder, "content", null)
    }.onFailure {
        Log.warn("SlideGround", "Color key could not be applied: ${it.message}")
    }.getOrNull()
}

/** A copy of [bitmap] with [key] taken out, or null when the shader could not be used. */
internal fun keyedCopy(bitmap: ImageBitmap, key: ColorKey): ImageBitmap? {
    val filter = filterFor(key) ?: return null
    val surface = Surface.makeRasterN32Premul(bitmap.width, bitmap.height)
    val paint = Paint().apply { imageFilter = filter }
    surface.canvas.drawImage(Image.makeFromBitmap(bitmap.asSkiaBitmap()), 0f, 0f, paint)
    return surface.makeImageSnapshot().toComposeImageBitmap()
}

/**
 * [this] with everything drawn after it keyed by [key] as it is drawn; unchanged when there is none.
 * For what changes from frame to frame: what stays the same is cheaper through [rememberKeyed].
 */
@Composable
fun Modifier.colorKey(key: ColorKey?): Modifier {
    val effect = remember(key) { key?.let(::filterFor)?.asComposeRenderEffect() } ?: return this
    return this.graphicsLayer { renderEffect = effect }
}
