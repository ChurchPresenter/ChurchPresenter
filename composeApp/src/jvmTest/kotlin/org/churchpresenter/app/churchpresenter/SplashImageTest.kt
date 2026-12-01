package org.churchpresenter.app.churchpresenter

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import org.jetbrains.skia.EncodedImageFormat
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import javax.imageio.ImageIO
import javax.swing.SwingUtilities
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** How far a colour channel may differ between one machine's rendering and another's. */
private const val TOLERANCE = 6

/** Places on the card, clear of the icon and the lettering, and the corners outside it. */
private val POINTS = listOf(
    1 to 1, 438 to 138, 12 to 70, 200 to 16, 420 to 30, 420 to 110, 200 to 124, 110 to 120, 220 to 100,
)

/**
 * The picture the launcher shows (`appResources/common/splash.png`) is a saved rendering of
 * [SplashCard]. This holds the two together where fonts play no part: size, card, colours and the
 * clear edge. A change to the card means drawing both pictures again from `SplashCard(message = "")`.
 */
class SplashImageTest {

    private fun rendered(scale: Int): BufferedImage {
        lateinit var bytes: ByteArray
        SwingUtilities.invokeAndWait {
            val scene = ImageComposeScene(SPLASH_WIDTH * scale, SPLASH_HEIGHT * scale, Density(scale.toFloat())) {
                SplashCard(message = "")
            }
            bytes = scene.render().encodeToData(EncodedImageFormat.PNG)!!.bytes
            scene.close()
        }
        return ImageIO.read(ByteArrayInputStream(bytes))
    }

    private fun check(name: String, scale: Int) {
        val saved = ImageIO.read(File("src/jvmMain/appResources/common/$name"))
        assertEquals(SPLASH_WIDTH * scale to SPLASH_HEIGHT * scale, saved.width to saved.height)
        val now = rendered(scale)
        POINTS.forEach { (x, y) ->
            val expected = now.getRGB(x * scale, y * scale)
            val actual = saved.getRGB(x * scale, y * scale)
            val apart = listOf(0, 8, 16, 24).maxOf { abs((expected ushr it and 255) - (actual ushr it and 255)) }
            assertTrue(apart <= TOLERANCE, "$name differs from SplashCard at $x,$y by $apart")
        }
    }

    @Test
    fun `the launch picture matches the card`() = check("splash.png", 1)

    @Test
    fun `the sharp launch picture matches the card`() = check("splash@2x.png", 2)
}
