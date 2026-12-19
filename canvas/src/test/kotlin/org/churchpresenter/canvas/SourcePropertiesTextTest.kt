@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.canvas

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.churchpresenter.core.models.scene.SceneSource
import org.churchpresenter.sharedui.utils.Utils
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The Text source: the text itself, its font, size, colour, alignment, spacing, curve and background.
 *
 * The background's None is not a value of its own in the model: it is the `#00000000` sentinel, so
 * choosing None writes that sentinel and a stored sentinel reads as None. The alignment buttons are
 * located by the name a screen reader hears ("Align Left"), and what each stores is asserted from the
 * model.
 *
 * Known gap: the "Edit in larger window" link opens a `DialogWindow`, a real AWT window, which throws
 * `HeadlessException` under the suite's headless JVM. The link is asserted to be on screen; it is
 * never clicked, and the dialog's own copy of the text field is not reached.
 */
class SourcePropertiesTextTest {

    /** Ordinals of the text panel's fields — the header owns the first six. */
    private object Field {
        const val TEXT = 6
        const val LETTER_SPACING = 7
        const val CURVE = 8
        const val FONT_SIZE = 9
    }

    /** Ordinals within the panel's six alignment buttons, in the order the group lays them out. */
    private object Align {
        const val RIGHT = "Align Right"
        const val CENTER = "Align Center"
        const val LEFT = "Align Left"
        const val BOTTOM = "Align Bottom"
        const val MIDDLE = "Align Middle"
        const val TOP = "Align Top"
        const val COUNT = 6
    }

    // ── What the panel displays ───────────────────────────────────────────────

    @Test
    fun `the section is headed and every control captioned`() = sourcePanel(Fixture.text()) { _ ->
        listOf(
            "TEXT",
            "Edit in larger window",
            "Letter Spacing",
            "Curve",
            "FONT SIZE",
            "BACKGROUND",
        ).forEach { caption ->
            onNodeWithText(caption).assertExists("\"$caption\" must caption a control on the text panel")
        }
        assertEquals(2, countOf("FONT"), "the font dropdown and the font colour are both captioned FONT")
        // The section heading and this source's own default content are both the word "Text".
        assertEquals(2, countOf(Label.TEXT), "the section must be headed, above a box holding \"Text\"")
    }

    @Test
    fun `the text panel adds six fields and no checkbox to the header`() = sourcePanel(Fixture.text()) { _ ->
        // The text box, the two sliders' inputs, the font size, and the font and background colours.
        textFields().assertCountEquals(12)
        checkboxes().assertCountEquals(0)
        // The four style buttons are checkboxes, so this counts the alignment ones.
        alignButtons().assertCountEquals(Align.COUNT)
        listOf("Bold", "Italic", "Underline", "Strikethrough").forEach {
            assertEquals(1, countNamed(it), "\"$it\" must be the text panel's own style button")
        }
    }

    @Test
    fun `every stored value is shown by the control that owns it`() {
        val styled = Fixture.text().copy(
            text = "Welcome home",
            fontFamily = "Verdana",
            fontSize = 72,
            fontColor = "#FFCC00",
            letterSpacing = 25f,
            curve = 40f,
        )
        sourcePanel(styled) { _ ->
            assertFieldShows("Welcome home", "the text box")
            assertFieldShows("72", "the font size field")
            assertFieldShows("25", "the letter spacing input")
            assertFieldShows("40", "the curve input")
            onNodeWithText("Verdana").assertExists("the font dropdown names the stored family")
            onNodeWithText("#FFCC00").assertExists("the colour field reads out its stored hex")
        }
    }

    @Test
    fun `the edit-in-a-larger-window link is on screen`() = sourcePanel(Fixture.text()) { _ ->
        // Never clicked: it opens a DialogWindow, which is a real AWT window and throws when headless.
        onNodeWithText("Edit in larger window").assertIsDisplayed()
    }

    // ── The text itself ───────────────────────────────────────────────────────

    @Test
    fun `typing text stores it and shows it`() = sourcePanel(Fixture.text()) { get ->
        typeField(Field.TEXT, "Grace and peace")

        assertEquals("Grace and peace", (get() as SceneSource.TextSource).text)
        assertFieldShows("Grace and peace", "the text box after typing")
    }

    @Test
    fun `text with line breaks is stored whole`() = sourcePanel(Fixture.text()) { get ->
        typeField(Field.TEXT, "First line\nSecond line")

        assertEquals(
            "First line\nSecond line",
            (get() as SceneSource.TextSource).text,
            "the box is multiline — a newline is content, not a commit",
        )
    }

    @Test
    fun `the text can be cleared`() = sourcePanel(Fixture.text()) { get ->
        typeField(Field.TEXT, "")

        assertEquals("", (get() as SceneSource.TextSource).text)
    }

    // ── Font ──────────────────────────────────────────────────────────────────

    @Test
    fun `the font dropdown offers the system's own families and stores the one chosen`() =
        sourcePanel(Fixture.text()) { get ->
            // Which families exist is the machine's business, so the family to pick is taken from
            // the same list the panel builds its menu from rather than hard-coded here — and from
            // the part of it the panel actually offers. The picker hides the system's own internal
            // faces, and on a Mac the first family the JDK reports is one of them.
            assertTrue(
                Utils.getAvailableSystemFonts().size > 1,
                "the machine must report more than one font family",
            )
            val chosen = uniquelyNamedFont()
            assertTrue(chosen != Fixture.text().fontFamily, "the family picked must be a change")

            chooseFont(showing = Fixture.text().fontFamily, option = chosen)

            assertEquals(chosen, (get() as SceneSource.TextSource).fontFamily, "the menu writes the family")
            assertEquals(
                Fixture.text().copy(fontFamily = chosen),
                get(),
                "and changes nothing else about the source",
            )
        }

    @Test
    fun `committing a font size stores it`() = sourcePanel(Fixture.text()) { get ->
        commitField(Field.FONT_SIZE, "96")

        assertEquals(96, (get() as SceneSource.TextSource).fontSize)
        assertFieldShows("96", "the font size field")
    }

    @Test
    fun `text that is not a number leaves the font size alone`() = sourcePanel(Fixture.text()) { get ->
        commitField(Field.FONT_SIZE, "huge")

        assertEquals(48, (get() as SceneSource.TextSource).fontSize, "the stored size is untouched")
    }

    // ── Colour ────────────────────────────────────────────────────────────────

    @Test
    fun `recolouring the font stores the new hex`() = sourcePanel(Fixture.text()) { get ->
        recolor(fromHex = "#FFFFFF", toHex = "#112233")

        assertEquals("#112233", (get() as SceneSource.TextSource).fontColor)
    }

    // ── Background ────────────────────────────────────────────────────────────

    @Test
    fun `no background is what the box shows out of the box`() = sourcePanel(Fixture.text()) { _ ->
        assertFieldShows("None", "the background field")
    }

    @Test
    fun `picking a background colour replaces the sentinel`() =
        sourcePanel(Fixture.text()) { get ->
            recolor(fromHex = "None", toHex = "#000000")

            assertEquals(
                "#000000",
                (get() as SceneSource.TextSource).backgroundColor,
                "a colour replaces the transparent sentinel",
            )
        }

    @Test
    fun `choosing None writes the sentinel`() {
        sourcePanel(Fixture.text().copy(backgroundColor = "#123456")) { get ->
            clearColor(fromHex = "#123456")

            assertEquals("#00000000", (get() as SceneSource.TextSource).backgroundColor)
            assertFieldShows("None", "the background field")
        }
    }

    @Test
    fun `the sentinel is recognised whatever case it was stored in`() {
        sourcePanel(Fixture.text().copy(backgroundColor = "#00000000".lowercase())) { _ ->
            assertFieldShows("None", "the background field")
        }
    }

    @Test
    fun `recolouring an opaque background stores the new hex`() {
        sourcePanel(Fixture.text().copy(backgroundColor = "#123456")) { get ->
            recolor(fromHex = "#123456", toHex = "#654321")

            val source = get() as SceneSource.TextSource
            assertEquals("#654321", source.backgroundColor)
            assertEquals("#FFFFFF", source.fontColor, "and the font colour is untouched")
        }
    }

    // ── Alignment ─────────────────────────────────────────────────────────────

    @Test
    fun `the panel offers three horizontal and three vertical alignment buttons`() =
        sourcePanel(Fixture.text()) { _ ->
            alignButtons().assertCountEquals(Align.COUNT)
        }

    @Test
    fun `aligning left stores left`() = sourcePanel(Fixture.text()) { get ->
        clickAlign(Align.LEFT)
        waitForIdle()

        assertEquals("left", (get() as SceneSource.TextSource).horizontalAlignment)
        assertEquals("center", (get() as SceneSource.TextSource).verticalAlignment, "vertical is untouched")
    }

    @Test
    fun `aligning right stores right`() = sourcePanel(Fixture.text()) { get ->
        clickAlign(Align.RIGHT)
        waitForIdle()

        assertEquals("right", (get() as SceneSource.TextSource).horizontalAlignment)
    }

    @Test
    fun `aligning centre stores center`() {
        sourcePanel(Fixture.text().copy(horizontalAlignment = "left")) { get ->
            clickAlign(Align.CENTER)
            waitForIdle()

            assertEquals("center", (get() as SceneSource.TextSource).horizontalAlignment)
        }
    }

    @Test
    fun `aligning to the top stores top`() = sourcePanel(Fixture.text()) { get ->
        clickAlign(Align.TOP)
        waitForIdle()

        assertEquals("top", (get() as SceneSource.TextSource).verticalAlignment)
        assertEquals("center", (get() as SceneSource.TextSource).horizontalAlignment, "horizontal is untouched")
    }

    @Test
    fun `aligning to the bottom stores bottom`() = sourcePanel(Fixture.text()) { get ->
        clickAlign(Align.BOTTOM)
        waitForIdle()

        assertEquals("bottom", (get() as SceneSource.TextSource).verticalAlignment)
    }

    @Test
    fun `aligning to the middle stores center`() {
        sourcePanel(Fixture.text().copy(verticalAlignment = "top")) { get ->
            clickAlign(Align.MIDDLE)
            waitForIdle()

            assertEquals("center", (get() as SceneSource.TextSource).verticalAlignment)
        }
    }

    // ── Letter spacing and curve ──────────────────────────────────────────────

    @Test
    fun `dragging letter spacing to its far end tracks the text out`() = sourcePanel(Fixture.text()) { get ->
        tapSliderUnder("Letter Spacing", fraction = 1f)

        assertEquals(100f, (get() as SceneSource.TextSource).letterSpacing, "the range tops out at 100%")
        assertFieldShows("100", "the letter spacing input follows the track")
    }

    @Test
    fun `dragging letter spacing to its near end tightens it past zero`() = sourcePanel(Fixture.text()) { get ->
        tapSliderUnder("Letter Spacing", fraction = 0f)

        assertEquals(-20f, (get() as SceneSource.TextSource).letterSpacing, "the range starts at -20%")
    }

    @Test
    fun `typing a letter spacing stores it`() = sourcePanel(Fixture.text()) { get ->
        // The slider's own input holds what is typed until Done, like every other numeric field.
        commitField(Field.LETTER_SPACING, "35")

        assertEquals(35f, (get() as SceneSource.TextSource).letterSpacing)
    }

    @Test
    fun `dragging the curve to its far end arches the line`() = sourcePanel(Fixture.text()) { get ->
        tapSliderUnder("Curve", fraction = 1f)

        assertEquals(200f, (get() as SceneSource.TextSource).curve, "the curve runs to two full turns")
    }

    @Test
    fun `dragging the curve to its near end cups it`() = sourcePanel(Fixture.text()) { get ->
        tapSliderUnder("Curve", fraction = 0f)

        assertEquals(-200f, (get() as SceneSource.TextSource).curve, "and as far the other way")
    }

    @Test
    fun `a mid-track tap on the curve lands between the ends`() = sourcePanel(Fixture.text()) { get ->
        tapSliderUnder("Curve", fraction = 0.5f)

        val curve = (get() as SceneSource.TextSource).curve
        assertTrue(curve > -200f && curve < 200f, "a mid-track tap lands inside the range, was $curve")
    }

    @Test
    fun `the text is straight out of the box`() = sourcePanel(Fixture.text()) { get ->
        assertEquals(0f, (get() as SceneSource.TextSource).curve)
        assertEquals(0f, (get() as SceneSource.TextSource).letterSpacing)
    }

    // ── The four style buttons ────────────────────────────────────────────────

    @Test
    fun `every face is off out of the box`() = sourcePanel(Fixture.text()) { get ->
        val source = get() as SceneSource.TextSource
        assertEquals(false, source.bold)
        assertEquals(false, source.italic)
        assertEquals(false, source.underline)
        assertEquals(false, source.strikethrough)
    }

    @Test
    fun `Bold stores bold and nothing else`() = sourcePanel(Fixture.text()) { get ->
        clickStyleButton("Bold")

        assertEquals(Fixture.text().copy(bold = true), get(), "B may write only the bold flag")
    }

    @Test
    fun `Italic stores italic and nothing else`() = sourcePanel(Fixture.text()) { get ->
        clickStyleButton("Italic")

        assertEquals(Fixture.text().copy(italic = true), get())
    }

    @Test
    fun `Underline stores underline and nothing else`() = sourcePanel(Fixture.text()) { get ->
        clickStyleButton("Underline")

        assertEquals(Fixture.text().copy(underline = true), get())
    }

    @Test
    fun `Strikethrough stores strikethrough and nothing else`() = sourcePanel(Fixture.text()) { get ->
        clickStyleButton("Strikethrough")

        assertEquals(Fixture.text().copy(strikethrough = true), get())
    }

    @Test
    fun `Outline strokes the text and nothing else`() = sourcePanel(Fixture.text()) { get ->
        clickStyleButton("Outline")

        assertEquals(Fixture.text().copy(outline = Fixture.text().outline.copy(enabled = true)), get())
    }

    @Test
    fun `a face stored on is turned back off by its own button`() {
        sourcePanel(Fixture.text().copy(bold = true, italic = true)) { get ->
            clickStyleButton("Bold")

            val source = get() as SceneSource.TextSource
            assertEquals(false, source.bold)
            assertEquals(true, source.italic, "the other faces are untouched")
        }
    }

    @Test
    fun `italic, underline and strikethrough each turn back off`() {
        val allOn = Fixture.text().copy(italic = true, underline = true, strikethrough = true)
        sourcePanel(allOn) { get ->
            listOf("Italic", "Underline", "Strikethrough").forEach { clickStyleButton(it) }

            assertEquals(Fixture.text(), get(), "each button turns only its own face off")
        }
    }

    @Test
    fun `the outline caret opens its options, and Cancel closes them leaving the text alone`() =
        sourcePanel(Fixture.text()) { get ->
            clickStyleButton("Outline options")
            onNodeWithText("Apply").assertExists("the caret opens the outline's options")

            onNodeWithText("Apply").performClick()
            onNodeWithText("Cancel").performClick()
            waitForIdle()

            onNodeWithText("Apply").assertDoesNotExist()
            assertEquals(Fixture.text(), get(), "applying an untouched outline changes nothing")
        }

    @Test
    fun `the style row carries no text-backing control`() = sourcePanel(Fixture.text()) { _ ->
        onAllNodesWithContentDescription("Bold").assertCountEquals(1)
        onAllNodesWithText("A").assertCountEquals(0)
    }
}
