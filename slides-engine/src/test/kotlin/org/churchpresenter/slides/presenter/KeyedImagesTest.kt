package org.churchpresenter.slides.presenter

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.registerSkikoComposeImplementation
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.churchpresenter.settings.ColorKey
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame

/** The keyed slides every output shares: each worked out once, and only the last few kept. */
class KeyedImagesTest {

    // No scene exists here to register Compose's graphics, which a bitmap needs.
    init {
        @OptIn(InternalComposeUiApi::class)
        registerSkikoComposeImplementation()
    }

    private val key = ColorKey(keyEnabled = true)
    private val black = solidColorBitmap(4, 4, Color.Black)
    private val images = KeyedImages(limit = 2)

    @Test
    fun `the key color comes out transparent, at the picture's own size`() = runBlocking {
        val keyed = assertNotNull(images.of("a", key) { solidColorBitmap(6, 4, Color.Black) })
        assertEquals(6 to 4, keyed.width to keyed.height)
        assertEquals(0f, keyed.toPixelMap()[3, 2].alpha)
    }

    @Test
    fun `outputs asking together share one piece of work`() = runBlocking {
        val drawn = AtomicInteger()
        val all = List(5) {
            async {
                images.of("a", key) {
                    drawn.incrementAndGet()
                    black
                }
            }
        }.awaitAll()
        assertEquals(1, drawn.get())
        all.forEach { assertSame(all.first(), it) }
    }

    @Test
    fun `it is ready only once it has been worked out, and per key`() = runBlocking {
        assertNull(images.ready("a", key))
        val keyed = images.of("a", key) { black }
        assertSame(keyed, images.ready("a", key))
        assertNull(images.ready("a", key.copy(keyColor = "#FFFFFF")))
    }

    @Test
    fun `the one longest unused is let go first`() = runBlocking {
        images.of("a", key) { black }
        images.of("b", key) { black }
        images.of("a", key) { black }
        images.of("c", key) { black }
        assertNotNull(images.ready("a", key))
        assertNull(images.ready("b", key))
        assertNotNull(images.ready("c", key))
        Unit
    }
}
