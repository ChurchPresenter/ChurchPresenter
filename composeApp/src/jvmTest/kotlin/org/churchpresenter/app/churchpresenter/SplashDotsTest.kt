package org.churchpresenter.app.churchpresenter

import java.awt.image.BufferedImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The loading dots drawn by AWT on the launcher's splash. */
class SplashDotsTest {

    private fun alphaAt(image: BufferedImage, dot: Int) =
        image.getRGB((FIRST_DOT_X + DOT_SPACING * dot).toInt(), DOT_Y.toInt()) ushr 24

    private fun drawn(atMs: Long, onto: BufferedImage = blank()) =
        onto.also { image ->
            image.createGraphics().run {
                drawSplashDots(this, atMs)
                dispose()
            }
        }

    private fun blank() = BufferedImage(SPLASH_WIDTH, SPLASH_HEIGHT, BufferedImage.TYPE_INT_ARGB)

    @Test
    fun `each dot is brightest a third of a turn after the one before, and dim at the other end`() {
        val third = (DOT_CYCLE_MS / DOT_COUNT).toLong()
        repeat(DOT_COUNT) { index ->
            assertEquals(1f, dotAlpha(third * index, index), absoluteTolerance = 0.001f)
            assertEquals(1f, dotAlpha(third * index + DOT_CYCLE_MS, index), absoluteTolerance = 0.001f)
            assertEquals(0.25f, dotAlpha(third * index + DOT_CYCLE_MS / 2, index), absoluteTolerance = 0.001f)
        }
    }

    @Test
    fun `a frame draws every dot at its own strength and nothing elsewhere`() {
        val image = drawn(0)

        assertEquals(255, alphaAt(image, 0))
        assertTrue(alphaAt(image, 1) in 1..200)
        assertTrue(alphaAt(image, 2) in 1..200)
        assertEquals(0, image.getRGB(0, 0) ushr 24)
    }

    @Test
    fun `a frame replaces the last rather than building up on it`() {
        val later = (DOT_CYCLE_MS / 2).toLong()
        val reused = drawn(later, onto = drawn(0))

        assertEquals(alphaAt(drawn(later), 0), alphaAt(reused, 0))
    }

    @Test
    fun `the animation runs frame after frame until one says to stop`() {
        val times = mutableListOf<Long>()
        animateDots(pauseMs = 1) { at ->
            times.add(at)
            times.size < 3
        }

        assertEquals(3, times.size)
        assertEquals(times.sorted(), times)
    }

    @Test
    fun `with no launch splash there is nothing to animate`() {
        animateLaunchSplash()
    }
}
