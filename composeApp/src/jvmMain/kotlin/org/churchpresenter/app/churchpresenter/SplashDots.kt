package org.churchpresenter.app.churchpresenter

import java.awt.AlphaComposite
import java.awt.Color
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.SplashScreen
import java.awt.geom.Ellipse2D
import kotlin.math.PI
import kotlin.math.cos

// The loading animation: three dots brightening in turn. Drawn twice, by AWT on the launcher's
// splash and by Compose on the loading screen, so both read their shape and timing from here.
internal const val DOT_COUNT = 3
internal const val DOT_RADIUS = 3.5f
internal const val DOT_SPACING = 14f

/** The centre of the first dot, from the splash's top left corner. */
internal const val FIRST_DOT_X = 138f
internal const val DOT_Y = 106f

private const val DOT_DIAMETER = DOT_RADIUS * 2

/** The patch wiped before each frame: the row of dots with a dot's width to spare. */
private const val WIPE_WIDTH = DOT_SPACING * (DOT_COUNT - 1) + DOT_DIAMETER * 2
private const val WIPE_HEIGHT = DOT_DIAMETER * 2

/** One full turn of the animation. */
internal const val DOT_CYCLE_MS = 1_200

internal const val DOT_RGB = 0xFFD98A

private const val DIMMEST = 0.25f
private const val FRAME_MS = 40L

/** How solid dot [index] is [atMs] into the animation, from [DIMMEST] to 1; each peaks after the one before. */
internal fun dotAlpha(atMs: Long, index: Int): Float {
    val turn = (atMs % DOT_CYCLE_MS).toFloat() / DOT_CYCLE_MS - index.toFloat() / DOT_COUNT
    val wave = (1 + cos(2 * PI * turn)) / 2
    return DIMMEST + (1 - DIMMEST) * (wave * wave).toFloat()
}

/** Draws the dots as they stand [atMs] in, over whatever [graphics] last had in their place. */
internal fun drawSplashDots(graphics: Graphics2D, atMs: Long) {
    graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
    graphics.composite = AlphaComposite.Clear
    graphics.fillRect(
        (FIRST_DOT_X - DOT_DIAMETER).toInt(),
        (DOT_Y - DOT_DIAMETER).toInt(),
        WIPE_WIDTH.toInt(),
        WIPE_HEIGHT.toInt(),
    )
    graphics.composite = AlphaComposite.SrcOver
    repeat(DOT_COUNT) { index ->
        val rgb = Color(DOT_RGB)
        graphics.color = Color(rgb.red, rgb.green, rgb.blue, (dotAlpha(atMs, index) * rgb.alpha).toInt())
        val x = FIRST_DOT_X + DOT_SPACING * index
        graphics.fill(Ellipse2D.Float(x - DOT_RADIUS, DOT_Y - DOT_RADIUS, DOT_DIAMETER, DOT_DIAMETER))
    }
}

/**
 * Animates the dots on the launcher's splash from a thread of its own, so they move while the app's
 * threads are busy starting up. Does nothing without a splash, and ends when the first window takes
 * the splash down.
 */
internal fun animateLaunchSplash() {
    val splash = runCatching { SplashScreen.getSplashScreen() }.getOrNull() ?: return
    Thread {
        // A closed splash answers every call with IllegalStateException, which is the way out.
        runCatching {
            val graphics = splash.createGraphics()
            animateDots {
                if (!splash.isVisible) return@animateDots false
                drawSplashDots(graphics, it)
                splash.update()
                true
            }
        }
    }.apply { isDaemon = true }.start()
}

/** Calls [frame] with how long the animation has run, every [pauseMs], until it answers false. */
internal fun animateDots(pauseMs: Long = FRAME_MS, frame: (atMs: Long) -> Boolean) {
    val started = System.currentTimeMillis()
    while (frame(System.currentTimeMillis() - started)) Thread.sleep(pauseMs)
}
