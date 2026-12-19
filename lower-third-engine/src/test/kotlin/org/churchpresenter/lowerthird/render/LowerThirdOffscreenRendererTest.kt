package org.churchpresenter.lowerthird.render

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.churchpresenter.lottiegen.lottie.LottieGenerator
import org.churchpresenter.lottiegen.model.LottieGenConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertTrue

class LowerThirdOffscreenRendererTest {

    private val lottieJson =
        """{"v":"5.5.2","fr":30,"ip":0,"op":30,"w":10,"h":10,"nm":"test","ddd":0,"assets":[],"layers":[]}"""

    @Test
    fun `renderStill returns a pixel buffer sized to the requested canvas`() = runBlocking {
        // The midpoint by default: lower thirds are empty at frame 0.
        val pixels = LowerThirdOffscreenRenderer(10, 10).renderStill(lottieJson)

        assertEquals(100, pixels.size)
    }

    @Test
    fun `a session opened at its defaults renders from the first frame`() = runBlocking {
        val size = LowerThirdOffscreenRenderer(10, 10).withSession(lottieJson) { renderFrame -> renderFrame(0f).size }

        assertEquals(100, size)
    }

    @Test
    fun `renderAllFrames returns the requested number of correctly-sized frames`() = runBlocking {
        val frames = LowerThirdOffscreenRenderer(10, 10).renderAllFrames(lottieJson, frameCount = 3)

        assertEquals(3, frames.size)
        frames.forEach { assertEquals(100, it.size) }
    }

    @Test
    fun `renderAllFrames with a single frame does not divide by zero`() = runBlocking {
        val frames = LowerThirdOffscreenRenderer(10, 10).renderAllFrames(lottieJson, frameCount = 1)

        assertEquals(1, frames.size)
        assertEquals(100, frames[0].size)
    }

    @Test
    fun `each returned frame is an independent copy, not a shared buffer`() = runBlocking {
        val frames = LowerThirdOffscreenRenderer(10, 10).renderAllFrames(lottieJson, frameCount = 2)

        assertNotSame(frames[0], frames[1])
    }

    @Test
    fun `a lower third in Tamil is drawn, the same whichever shaping its file asks for`() = runBlocking {
        val tamil = LottieGenConfig(
            canvasW = 640,
            canvasH = 360,
            fontFamily = "Noto Sans Tamil",
            nameTransform = "none",
            nameText = "கர்த்தர் நல்லவர் என்பதை ருசித்துப்பாருங்கள்",
            baseSize = 40,
        )
        fun render(mode: String): IntArray {
            val lottie = LottieGenerator.generate(tamil.copy(textShaping = mode))
            val json = Json.encodeToString(JsonObject.serializer(), lottie)
            return runBlocking { LowerThirdOffscreenRenderer(640, 360).renderStill(json, progress = 0.5f) }
        }
        val lines = render("auto")
        // The renderer waits for the fonts as well as the parse, so the first frame is never blank
        assertTrue(lines.count { (it ushr 24) != 0 } > 0, "the band and its text are drawn")
        // Compottie 2.4 shapes every script itself, so the setting no longer changes the picture.
        assertTrue(lines.contentEquals(render("letters")), "letter by letter reads like whole lines")
    }
}
