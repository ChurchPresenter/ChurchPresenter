@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.canvas

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onNodeWithText
import org.churchpresenter.core.models.scene.SceneSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The Color source: a colour, an opacity, and a gradient that unfolds four more controls when it is
 * switched on.
 *
 * The gradient checkbox is the structural control here — half this panel does not exist until it is
 * ticked, so what it reveals and hides is asserted as carefully as what it stores. The Position
 * slider is the other thing worth pinning: it is the one control on the whole panel whose displayed
 * units are not its stored units, showing 0–100 for a fraction stored as 0–1.
 */
class SourcePropertiesColorTest {

    /** With the gradient on: the header's six, the two colours' hex, then the angle and position inputs. */
    private object Field {
        const val ANGLE = 8
        const val POSITION = 9
    }

    private fun gradient() = Fixture.color().copy(isGradient = true)

    // ── What the panel displays ───────────────────────────────────────────────

    @Test
    fun `the section is headed and the flat-colour controls captioned`() = sourcePanel(Fixture.color()) { _ ->
        onNodeWithText(Label.COLOR).assertIsDisplayed()
        onNodeWithText("COLOR 1").assertIsDisplayed()
        onNodeWithText("Gradient").assertIsDisplayed()
    }

    @Test
    fun `a flat colour shows its hex and full opacity`() = sourcePanel(Fixture.color()) { _ ->
        onNodeWithText("#000000").assertExists("the colour field reads out its stored hex")
        // A solid colour shows no opacity of its own; only the header's opacity reads 100%.
        assertEquals(1, countOf("100%"), "the colour field adds no read-out at full strength")
    }

    @Test
    fun `a flat colour offers no gradient control at all`() = sourcePanel(Fixture.color()) { _ ->
        listOf("COLOR 2", "Angle", "Position").forEach { caption ->
            assertEquals(0, countOf(caption), "\"$caption\" belongs to the gradient, which is off")
        }
        checkboxes().assertCountEquals(1)
        textFields().assertCountEquals(7) // the header's six, and the colour's hex
    }

    @Test
    fun `a gradient captions all four of its own controls`() = sourcePanel(gradient()) { _ ->
        onNodeWithText("COLOR 2").assertIsDisplayed()
        onNodeWithText("Angle").assertExists()
        onNodeWithText("Position").assertExists()
        onNodeWithText("#FFFFFF").assertExists("the second colour reads out its stored hex")
    }

    @Test
    fun `a gradient shows its angle and position in the units an operator reads`() {
        sourcePanel(gradient().copy(gradientAngle = 90f, gradientPosition = 0.25f)) { _ ->
            assertFieldShows("90", "the angle input")
            assertFieldShows("25", "the position input — a stored 0.25 reads as 25%")
        }
    }

    // ── The gradient toggle ───────────────────────────────────────────────────

    @Test
    fun `the gradient is off out of the box`() = sourcePanel(Fixture.color()) { _ ->
        checkboxes()[0].assertIsOff()
    }

    @Test
    fun `ticking Gradient stores the flag and unfolds the gradient controls`() =
        sourcePanel(Fixture.color()) { get ->
            toggleCheckbox(0)

            assertEquals(true, (get() as SceneSource.ColorSource).isGradient)
            assertEquals(
                Fixture.color().copy(isGradient = true),
                get(),
                "ticking the box may change only that flag",
            )
            checkboxes()[0].assertIsOn()
            onNodeWithText("COLOR 2").assertExists("the second colour appears with it")
            onNodeWithText("Angle").assertExists()
        }

    @Test
    fun `unticking Gradient folds them away again`() = sourcePanel(gradient()) { get ->
        toggleCheckbox(0)

        assertEquals(false, (get() as SceneSource.ColorSource).isGradient)
        assertEquals(0, countOf("COLOR 2"), "the second colour goes with it")
        assertEquals(0, countOf("Angle"))
        textFields().assertCountEquals(7)
    }

    // ── Colours ───────────────────────────────────────────────────────────────

    @Test
    fun `recolouring the first colour stores the new hex`() = sourcePanel(Fixture.color()) { get ->
        recolor(fromHex = "#000000", toHex = "#FF8800")

        assertEquals("#FF8800", (get() as SceneSource.ColorSource).color)
    }

    @Test
    fun `recolouring the second colour stores it without touching the first`() = sourcePanel(gradient()) { get ->
        recolor(fromHex = "#FFFFFF", toHex = "#0044CC")

        val source = get() as SceneSource.ColorSource
        assertEquals("#0044CC", source.gradientColor2, "the second colour takes the new value")
        assertEquals("#000000", source.color, "and the first is untouched")
    }

    // ── Opacity, carried by each colour ───────────────────────────────────────

    @Test
    fun `a fully see-through first colour stores no opacity`() =
        sourcePanel(Fixture.color()) { get ->
            recolor(fromHex = "#000000", toHex = "#00000000")

            val source = get() as SceneSource.ColorSource
            assertEquals(0f, source.sourceOpacity)
            assertEquals("#000000", source.color, "the colour itself is kept without its opacity")
            onNodeWithText("0%").assertExists("the field reads out the opacity beside the hex")
        }

    @Test
    fun `a solid first colour stores full opacity`() {
        sourcePanel(Fixture.color().copy(sourceOpacity = 0.3f)) { get ->
            onNodeWithText("30%").assertExists("a see-through colour reads out its opacity")
            recolor(fromHex = "#000000", toHex = "#000000FF")

            assertEquals(1f, (get() as SceneSource.ColorSource).sourceOpacity)
            assertEquals(0, countOf("30%"), "and the read-out goes")
        }
    }

    @Test
    fun `the second colour carries the gradient's own opacity`() {
        sourcePanel(gradient().copy(gradientColor2Opacity = 0.9f)) { get ->
            recolor(fromHex = "#FFFFFF", toHex = "#FFFFFF00")

            val source = get() as SceneSource.ColorSource
            assertEquals(0f, source.gradientColor2Opacity, "the second colour writes the second opacity")
            assertEquals(1f, source.sourceOpacity, "and leaves the first alone")
        }
    }

    // ── Angle ─────────────────────────────────────────────────────────────────

    @Test
    fun `committing an angle turns the gradient`() = sourcePanel(gradient()) { get ->
        commitField(Field.ANGLE, "270")

        assertEquals(270f, (get() as SceneSource.ColorSource).gradientAngle)
        assertFieldShows("270", "the angle input after committing")
    }

    @Test
    fun `an angle past a full turn is clamped to the end of the range`() = sourcePanel(gradient()) { get ->
        commitField(Field.ANGLE, "400")

        assertEquals(360f, (get() as SceneSource.ColorSource).gradientAngle, "the range tops out at 360°")
    }

    @Test
    fun `an angle takes no minus sign`() = sourcePanel(gradient()) { get ->
        commitField(Field.ANGLE, "-45")

        assertEquals(
            45f,
            (get() as SceneSource.ColorSource).gradientAngle,
            "the range starts at 0°, so the minus is refused",
        )
    }

    @Test
    fun `text that is not a number leaves the angle alone`() {
        sourcePanel(gradient().copy(gradientAngle = 120f)) { get ->
            commitField(Field.ANGLE, "diagonal")

            assertEquals(120f, (get() as SceneSource.ColorSource).gradientAngle)
            assertFieldShows("120", "the angle input after rejecting the typed text")
        }
    }

    @Test
    fun `dragging the angle slider to its far end is a full turn`() = sourcePanel(gradient()) { get ->
        tapSliderUnder("Angle", fraction = 1f)

        assertEquals(360f, (get() as SceneSource.ColorSource).gradientAngle)
        assertFieldShows("360", "the input beside the slider follows it")
    }

    // ── Position ──────────────────────────────────────────────────────────────

    @Test
    fun `committing a position stores it as a fraction`() = sourcePanel(gradient()) { get ->
        commitField(Field.POSITION, "80")

        assertEquals(
            0.8f,
            (get() as SceneSource.ColorSource).gradientPosition,
            "the input reads 0–100 but the model stores 0–1",
        )
        assertFieldShows("80", "the position input after committing")
    }

    @Test
    fun `a position past the end of the range is clamped`() = sourcePanel(gradient()) { get ->
        commitField(Field.POSITION, "500")

        assertEquals(1f, (get() as SceneSource.ColorSource).gradientPosition, "a fraction cannot exceed 1")
    }

    @Test
    fun `a position takes no minus sign`() = sourcePanel(gradient()) { get ->
        commitField(Field.POSITION, "-20")

        assertEquals(0.2f, (get() as SceneSource.ColorSource).gradientPosition, "the minus is refused")
    }

    @Test
    fun `dragging the position slider moves the gradient's midpoint`() = sourcePanel(gradient()) { get ->
        tapSliderUnder("Position", fraction = 1f)

        assertEquals(1f, (get() as SceneSource.ColorSource).gradientPosition)
    }

    @Test
    fun `a mid-track tap on the position slider lands between the ends`() = sourcePanel(gradient()) { get ->
        tapSliderUnder("Position", fraction = 0.5f)

        val position = (get() as SceneSource.ColorSource).gradientPosition
        assertTrue(position > 0f && position < 1f, "a mid-track tap lands inside the range, was $position")
    }
}
