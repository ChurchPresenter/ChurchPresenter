package org.churchpresenter.presentationengine

import org.churchpresenter.presentationengine.fonts.PostScriptName
import org.churchpresenter.presentationengine.fonts.SlideFontRegistry
import org.junit.jupiter.api.Test
import java.awt.Font
import java.awt.GraphicsEnvironment
import java.awt.image.BufferedImage
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SlideFontRegistryTest {

    @Test
    fun `bundled font registers and resolves by family`() {
        val stream = assertNotNull(
            javaClass.getResourceAsStream("/fonts/OpenSans-Regular.ttf"),
            "test font resource missing",
        )
        val family = assertNotNull(SlideFontRegistry.registerFontStream(stream))
        assertEquals("Open Sans", family)
        assertTrue(SlideFontRegistry.isFamilyAvailable("Open Sans"))
        assertTrue(SlideFontRegistry.isFamilyAvailable("open sans"), "family lookup must be case-insensitive")
    }

    @Test
    fun `unknown family substitutes to an available one`() {
        javaClass.getResourceAsStream("/fonts/OpenSans-Regular.ttf")?.let {
            SlideFontRegistry.registerFontStream(it)
        }
        val resolved = SlideFontRegistry.resolveFamily("Definitely Not A Font 123")
        assertTrue(
            SlideFontRegistry.isFamilyAvailable(resolved) || resolved == Font.SANS_SERIF,
            "resolveFamily must return a renderable family, got $resolved",
        )
    }

    @Test
    fun `calibri substitution prefers the table over the generic default`() {
        javaClass.getResourceAsStream("/fonts/OpenSans-Regular.ttf")?.let {
            SlideFontRegistry.registerFontStream(it)
        }
        val resolved = SlideFontRegistry.resolveFamily("Calibri")
        // Whatever the platform offers, the result must be a real, available family.
        assertTrue(SlideFontRegistry.isFamilyAvailable(resolved), "got unavailable family $resolved")
    }

    @Test
    fun `a PostScript name resolves to its family, not to the generic default`() {
        // Keynote never writes the AWT family name — it writes the PostScript name. Resolving
        // "Arial-BoldMT" to the fallback silently re-wraps slides, because the substitute is a
        // different width: 38pt bold measured 922pt as Arial and 987pt as Open Sans, which is one
        // extra line in the 952.8pt text box of the deck this test was written for.
        SlideFontRegistry.initialize(scanSystemDirs = false)
        // The bundled face is the one family every machine running this suite is guaranteed to
        // have, so it carries the assertion that does not depend on the platform's font set.
        javaClass.getResourceAsStream("/fonts/OpenSans-Regular.ttf")?.let {
            SlideFontRegistry.registerFontStream(it)
        }
        assertEquals("Open Sans", SlideFontRegistry.resolveFamily("OpenSans-Bold"))
        assertEquals("Open Sans", SlideFontRegistry.resolveFamily("OpenSans-BoldItalic"))
        assertEquals("Open Sans", SlideFontRegistry.resolveFamily("Open Sans"), "a plain family still resolves")

        for (postScript in listOf("Arial-BoldMT", "Arial-ItalicMT", "TimesNewRomanPS-BoldMT")) {
            val family = SlideFontRegistry.resolveFamily(postScript)
            assertTrue(
                SlideFontRegistry.isFamilyAvailable(family) || family == Font.SANS_SERIF,
                "$postScript must resolve to a renderable family, got $family",
            )
            assertFalse(family.contains('-'), "$postScript kept its style suffix: $family")
        }
        // Only assert the exact family where the platform actually has it.
        if (SlideFontRegistry.isFamilyAvailable("Arial")) {
            assertEquals("Arial", SlideFontRegistry.resolveFamily("Arial-BoldMT"))
        }
        if (SlideFontRegistry.isFamilyAvailable("Times New Roman")) {
            assertEquals("Times New Roman", SlideFontRegistry.resolveFamily("TimesNewRomanPS-BoldMT"))
        }
    }

    @Test
    fun `the style a PostScript name carries comes back with the family`() {
        SlideFontRegistry.initialize(scanSystemDirs = false)
        val bold = SlideFontRegistry.resolveFace("Arial-BoldMT")
        assertTrue(bold.bold, "the name says bold")
        assertFalse(bold.italic)

        val both = SlideFontRegistry.resolveFace("Avenir-BookOblique")
        assertTrue(both.italic, "oblique is italic")

        val plain = SlideFontRegistry.resolveFace("Georgia")
        assertFalse(plain.bold, "a bare family name asserts nothing about weight")
        assertFalse(plain.italic)
    }

    @Test
    fun `resolving works before anything has initialised the registry`() {
        // The engine renders outside the app too (the converter, the companion server, tests),
        // where nothing calls initialize; an empty index used to send every request to SansSerif.
        assertTrue(SlideFontRegistry.resolveFamily("Georgia").isNotEmpty())
        assertTrue(
            SlideFontRegistry.isFamilyAvailable(SlideFontRegistry.resolveFamily("Georgia")) ||
                SlideFontRegistry.resolveFamily("Georgia") == Font.SANS_SERIF,
        )
    }

    @Test
    fun `initialising without a directory scan is cheap and idempotent`() {
        // The scan is a startup cost measured in seconds on font-heavy machines; the family index
        // alone has to be enough for resolveFamily to work.
        SlideFontRegistry.initialize(scanSystemDirs = false)
        SlideFontRegistry.initialize(scanSystemDirs = false)
        javaClass.getResourceAsStream("/fonts/OpenSans-Regular.ttf")?.let {
            SlideFontRegistry.registerFontStream(it)
        }
        assertTrue(SlideFontRegistry.isFamilyAvailable("Open Sans"))
    }

    @Test
    fun `a family no machine could have installed resolves to no file`() {
        assertNull(
            SlideFontRegistry.findSystemFontFile("Definitely Not A Font 123", wantBold = false),
            "a name nothing is called must not match a font file",
        )
    }

    @Test
    fun `an empty family name is answered without scanning for it`() {
        assertNull(SlideFontRegistry.findSystemFontFile("   ", wantBold = true))
    }

    @Test
    fun `a font file that is found is a real file of a font type`() {
        // Which families exist is the machine's business; that the answer is usable is not.
        for (family in listOf("Arial", "Helvetica", "Verdana", "DejaVu Sans")) {
            val file = SlideFontRegistry.findSystemFontFile(family, wantBold = false) ?: continue
            assertTrue(file.isFile, "$family resolved to a path that is not a file: $file")
            assertTrue(
                file.extension.lowercase() in setOf("ttf", "otf", "ttc"),
                "$family resolved to something that is not a font: $file",
            )
        }
    }

    @Test
    fun `a bold request falls back to the regular cut rather than to nothing`() {
        for (family in listOf("Arial", "Helvetica", "Verdana", "DejaVu Sans")) {
            if (SlideFontRegistry.findSystemFontFile(family, wantBold = false) == null) continue
            assertNotNull(
                SlideFontRegistry.findSystemFontFile(family, wantBold = true),
                "$family has a regular cut, so a bold request must not come back empty-handed",
            )
            return
        }
    }

    // ── The POI font handler ────────────────────────────────────────────────────

    /**
     * A run that names no font arrives at the handler as a null [FontInfo]. That used to be fatal:
     * Kotlin's non-null check on the parameter threw before the method body ran, and the whole
     * slide render died rather than falling back to a face. Reported from the field against
     * `In Christus ist mein ganzer Halt.pptx`.
     */
    @Test
    fun `a run with no font of its own is given one instead of throwing`() {
        val image = BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB)
        val graphics = image.createGraphics()
        try {
            val mapped = SlideFontRegistry.drawFontManager.getMappedFont(graphics, null)
            assertNotNull(mapped, "a null font must be answered with a real one")
            assertTrue(
                mapped.typeface?.isNotBlank() == true,
                "the fallback must name a family, not an empty string",
            )
        } finally {
            graphics.dispose()
        }
    }

    @Test
    fun `a named font still comes back with a usable family`() {
        val image = BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB)
        val graphics = image.createGraphics()
        try {
            val mapped = SlideFontRegistry.drawFontManager.getMappedFont(graphics) { "Calibri" }
            assertTrue(
                mapped.typeface?.isNotBlank() == true,
                "an unavailable family must be substituted, never blanked",
            )
        } finally {
            graphics.dispose()
        }
    }

    @Test
    fun `Carlito ships with the engine, so Calibri always has its metric twin`() {
        assertTrue(SlideFontRegistry.isFamilyAvailable("Carlito"), "the bundled Carlito is registered on first use")
        val calibri = SlideFontRegistry.resolveFamily("Calibri")
        assertTrue(calibri == "Calibri" || calibri == "Carlito", "Calibri resolves to itself or its twin, got $calibri")
    }

    @Test
    fun `an installed face is found from its words in any order`() {
        // Every face on this machine whose name carries a width or weight a family cannot: asked
        // for with its words reversed, as PowerPoint writes "Helvetica Neue Bold Condensed" for
        // the face the system calls "HelveticaNeue-CondensedBold". Machines without such faces
        // have nothing to check.
        val faces = GraphicsEnvironment.getLocalGraphicsEnvironment().allFonts.map { it.fontName }
            .filter { PostScriptName.namesFaceOnlyStyle(it) }
            .distinctBy { PostScriptName.words(it).sorted() }
        for (face in faces.take(20)) {
            val reordered = PostScriptName.words(face).reversed().joinToString(" ")
            assertEquals(face, SlideFontRegistry.resolveFace(reordered).family, "\"$reordered\" is $face")
        }
    }

    @Test
    fun `a width or weight word is told apart from bold and italic`() {
        assertEquals(
            listOf("helvetica", "neue", "condensed", "bold"),
            PostScriptName.words("HelveticaNeue-CondensedBold"),
        )
        assertTrue(PostScriptName.namesFaceOnlyStyle("Helvetica Neue Bold Condensed"))
        assertTrue(PostScriptName.namesFaceOnlyStyle("HelveticaNeue-Medium"))
        assertFalse(PostScriptName.namesFaceOnlyStyle("Arial-BoldItalicMT"), "bold and italic a family can give")
        assertFalse(PostScriptName.namesFaceOnlyStyle("Calibri"))
    }

    @Test
    fun `a face word with no installed face falls back to the family`() {
        assertEquals("Carlito", SlideFontRegistry.resolveFace("Carlito Condensed").family)
    }
}
