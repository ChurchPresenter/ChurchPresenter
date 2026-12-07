package org.churchpresenter.hosanna.composables.foundation

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.churchpresenter.theme.ElevationLevel
import org.churchpresenter.theme.themeColorsFor
import org.churchpresenter.theme.ThemeMode
import org.churchpresenter.theme.StateAlpha
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent

class ButtonFoundationTest {

    private val c = themeColorsFor(ThemeMode.LIGHT)

    @Test
    fun `disabled outranks loading, loading outranks every interaction`() {
        assertEquals(ButtonState.Disabled, buttonState(false, true, true, true, true))
        assertEquals(ButtonState.Loading, buttonState(true, true, true, true, true))
        assertEquals(ButtonState.Pressed, buttonState(true, false, true, true, true))
        assertEquals(ButtonState.Focused, buttonState(true, false, true, false, true))
        assertEquals(ButtonState.Hovered, buttonState(true, false, true, false, false))
        assertEquals(ButtonState.Rest, buttonState(true, false, false, false, false))
    }

    @Test
    fun `each hierarchy and intent rests on its theme roles`() {
        val expected = mapOf(
            (ButtonHierarchy.Primary to ButtonIntent.Default) to (c.primary to c.onPrimary),
            (ButtonHierarchy.Primary to ButtonIntent.Critical) to (c.error to c.onError),
            (ButtonHierarchy.Primary to ButtonIntent.Neutral) to (c.secondary to c.onSecondary),
            (ButtonHierarchy.Secondary to ButtonIntent.Default) to (c.primaryContainer to c.onPrimaryContainer),
            (ButtonHierarchy.Secondary to ButtonIntent.Critical) to (c.errorContainer to c.onErrorContainer),
            (ButtonHierarchy.Secondary to ButtonIntent.Neutral) to
                (c.secondaryContainer to c.onSecondaryContainer),
            (ButtonHierarchy.Tertiary to ButtonIntent.Default) to (Color.Transparent to c.primary),
            (ButtonHierarchy.Tertiary to ButtonIntent.Critical) to (Color.Transparent to c.error),
            (ButtonHierarchy.Tertiary to ButtonIntent.Neutral) to (Color.Transparent to c.secondary),
            (ButtonHierarchy.Primary to ButtonIntent.Success) to (c.success to c.onSuccess),
            (ButtonHierarchy.Secondary to ButtonIntent.Success) to (c.successContainer to c.onSuccessContainer),
            (ButtonHierarchy.Tertiary to ButtonIntent.Success) to (Color.Transparent to c.success),
            (ButtonHierarchy.Primary to ButtonIntent.Warning) to (c.tertiary to c.onTertiary),
            (ButtonHierarchy.Secondary to ButtonIntent.Warning) to (c.tertiaryContainer to c.onTertiaryContainer),
            (ButtonHierarchy.Tertiary to ButtonIntent.Warning) to (Color.Transparent to c.tertiary),
            (ButtonHierarchy.Primary to ButtonIntent.Subtle) to (c.surfaceVariant to c.onSurfaceVariant),
            (ButtonHierarchy.Secondary to ButtonIntent.Subtle) to (c.surfaceVariant to c.onSurfaceVariant),
            (ButtonHierarchy.Tertiary to ButtonIntent.Subtle) to (Color.Transparent to c.onSurfaceVariant),
        )
        expected.forEach { (key, colors) ->
            assertEquals(colors, c.restColors(key.first, key.second), "$key")
            assertEquals(
                ButtonColors(colors.first, colors.second, null),
                c.buttonColors(key.first, key.second, ButtonState.Rest),
            )
        }
    }

    @Test
    fun `hover pressed and focus lay the content color over the container`() {
        listOf(c, themeColorsFor(ThemeMode.DARK)).forEach { colors ->
            ButtonHierarchy.entries.forEach { h ->
                ButtonIntent.entries.forEach { i ->
                    val (container, content) = colors.restColors(h, i)
                    fun layer(alpha: Float) = content.copy(alpha = alpha).compositeOver(container)
                    val hovered = colors.buttonColors(h, i, ButtonState.Hovered)
                    val pressed = colors.buttonColors(h, i, ButtonState.Pressed)
                    val focused = colors.buttonColors(h, i, ButtonState.Focused)
                    assertEquals(ButtonColors(layer(StateAlpha.HOVER), content, null), hovered)
                    assertEquals(ButtonColors(layer(StateAlpha.PRESSED), content, null), pressed)
                    assertEquals(
                        ButtonColors(
                            layer(StateAlpha.FOCUS),
                            content,
                            colors.primary.copy(alpha = StateAlpha.FOCUS_RING),
                        ),
                        focused,
                    )
                }
            }
        }
    }

    @Test
    fun `loading keeps the rest colors`() {
        ButtonHierarchy.entries.forEach { h ->
            ButtonIntent.entries.forEach { i ->
                assertEquals(c.buttonColors(h, i, ButtonState.Rest), c.buttonColors(h, i, ButtonState.Loading))
            }
        }
    }

    @Test
    fun `disabled looks the same for every intent`() {
        val content = c.onSurface.copy(alpha = StateAlpha.DISABLED_CONTENT)
        val filled = ButtonColors(c.disabledContainer, c.onDisabled, null)
        ButtonIntent.entries.forEach { i ->
            assertEquals(filled, c.buttonColors(ButtonHierarchy.Primary, i, ButtonState.Disabled))
            assertEquals(filled, c.buttonColors(ButtonHierarchy.Secondary, i, ButtonState.Disabled))
            assertEquals(
                ButtonColors(Color.Transparent, content, null),
                c.buttonColors(ButtonHierarchy.Tertiary, i, ButtonState.Disabled),
            )
        }
    }

    @Test
    fun `a disabled button is quieter than every enabled one in every theme`() {
        val failures = ThemeMode.entries.filter { it != ThemeMode.SYSTEM && it != ThemeMode.CUSTOM }.flatMap { mode ->
            val colors = themeColorsFor(mode)
            val disabled = colors.buttonColors(ButtonHierarchy.Primary, ButtonIntent.Default, ButtonState.Disabled)
            val fill = disabled.container.luminance()
            listOf(ButtonHierarchy.Primary, ButtonHierarchy.Secondary).flatMap { h ->
                ButtonIntent.entries.mapNotNull { i ->
                    val rest = colors.restColors(h, i).first.luminance()
                    val louder = if (colors.isDark) rest <= fill else rest >= fill
                    if (louder) "$mode $h $i" else null
                }
            }
        }
        assertTrue(failures.isEmpty(), "disabled is not the quietest: $failures")
    }

    @Test
    fun `only a primary button at rest, hovered or loading is raised`() {
        ButtonState.entries.forEach { state ->
            val raised = state in setOf(ButtonState.Rest, ButtonState.Hovered, ButtonState.Loading)
            assertEquals(
                if (raised) ElevationLevel.Level1 else ElevationLevel.Level0,
                buttonLevel(ButtonHierarchy.Primary, state),
                "$state",
            )
            assertEquals(ElevationLevel.Level0, buttonLevel(ButtonHierarchy.Secondary, state))
            assertEquals(ElevationLevel.Level0, buttonLevel(ButtonHierarchy.Tertiary, state))
        }
    }

    @Test
    fun `a floating button lifts on hover, drops when pressed and is flat when disabled`() {
        assertEquals(ElevationLevel.Level3, floatingLevel(ButtonState.Rest))
        assertEquals(ElevationLevel.Level3, floatingLevel(ButtonState.Focused))
        assertEquals(ElevationLevel.Level3, floatingLevel(ButtonState.Loading))
        assertEquals(ElevationLevel.Level4, floatingLevel(ButtonState.Hovered))
        assertEquals(ElevationLevel.Level1, floatingLevel(ButtonState.Pressed))
        assertEquals(ElevationLevel.Level0, floatingLevel(ButtonState.Disabled))
    }
}
