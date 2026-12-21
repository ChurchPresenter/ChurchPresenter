package org.churchpresenter.presentationengine

import org.apache.poi.xslf.usermodel.XMLSlideShow
import org.apache.poi.xslf.usermodel.XSLFTextRun
import org.churchpresenter.presentationengine.pptx.PowerPointDeckSupport
import org.openxmlformats.schemas.drawingml.x2006.main.CTRegularTextRun
import org.openxmlformats.schemas.drawingml.x2006.main.STSchemeColorVal
import java.awt.Color
import java.awt.Rectangle
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * A text highlight in a theme colour (`<a:schemeClr>`, what PowerPoint writes when the highlight
 * comes from the theme palette) is drawn. POI before 6.0 read only `<a:srgbClr>` and threw while
 * measuring the text, so the whole slide rendered as nothing.
 */
class PptxHighlightRenderTest {

    private val temp: File = Files.createTempDirectory("highlight-test").toFile()

    @AfterTest
    fun cleanUp() {
        temp.deleteRecursively()
    }

    private fun deckWithThemeHighlight(): File {
        val file = File(temp, "highlight.pptx")
        XMLSlideShow().use { ppt ->
            val box = ppt.createSlide().createTextBox()
            box.anchor = Rectangle(50, 50, 400, 100)
            val run: XSLFTextRun = box.addNewTextParagraph().addNewTextRun()
            run.setText("Highlighted")
            run.fontSize = 40.0
            run.setFontColor(Color.BLACK)
            // The run POI just built already carries an rPr (it holds `lang`).
            val runProperties = (run.xmlObject as CTRegularTextRun).let { it.rPr ?: it.addNewRPr() }
            runProperties.addNewHighlight().addNewSchemeClr().setVal(STSchemeColorVal.ACCENT_1)
            file.outputStream().use { ppt.write(it) }
        }
        return file
    }

    @Test
    fun `a theme-coloured highlight is drawn behind its text`() {
        PowerPointDeckSupport.open(deckWithThemeHighlight()).use { show ->
            val size = show.pageSize
            val image = BufferedImage(size.width, size.height, BufferedImage.TYPE_INT_ARGB)
            val graphics = image.createGraphics()
            try {
                org.apache.poi.sl.draw.DrawFactory.getInstance(graphics).getDrawable(show.slides[0]).draw(graphics)
            } finally {
                graphics.dispose()
            }
            val pixels = image.getRGB(0, 0, size.width, size.height, null, 0, size.width)

            assertTrue(pixels.any { it == OFFICE_ACCENT_1 }, "the theme's accent 1 is behind the text")
        }
    }
}

/** Accent 1 of the theme POI gives a new deck. */
private const val OFFICE_ACCENT_1 = 0xFF4F81BD.toInt()
