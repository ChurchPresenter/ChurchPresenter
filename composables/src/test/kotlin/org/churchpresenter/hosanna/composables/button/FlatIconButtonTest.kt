@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.hosanna.composables.button

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import org.churchpresenter.hosanna.composables.defaults.FlatIconButtonDefaults
import org.churchpresenter.hosanna.composables.foundation.ButtonState
import org.churchpresenter.hosanna.composables.foundation.ink
import org.churchpresenter.hosanna.composables.model.FlatIconButtonSize
import org.churchpresenter.hosanna.composables.model.IconTone
import org.churchpresenter.hosanna.composables.testing.HosannaSurface
import org.churchpresenter.hosanna.composables.testing.frozenSource
import org.churchpresenter.hosanna.composables.testing.settle
import org.churchpresenter.hosanna.composables.testing.testIcon
import org.churchpresenter.theme.StateAlpha
import org.churchpresenter.theme.ThemeMode
import org.churchpresenter.theme.themeColorsFor

class FlatIconButtonTest {

    @Test
    fun `the sides are the ones toolbars, rows and headers lay out`() {
        assertEquals(
            listOf(36, 32, 30, 28, 26, 24),
            FlatIconButtonSize.entries.map { FlatIconButtonDefaults.metrics(it).side.value.toInt() },
        )
    }

    @Test
    fun `each tone draws in its own theme color`() {
        val colors = themeColorsFor(ThemeMode.LIGHT)
        assertEquals(
            listOf(
                colors.onSurface,
                colors.onSurfaceVariant,
                colors.onSurface.copy(alpha = StateAlpha.DISABLED_CONTENT),
                colors.primary,
                colors.error,
                colors.success,
            ),
            IconTone.entries.map { colors.ink(it) },
        )
    }

    @Test
    fun `each size draws a square of its side`() = runComposeUiTest {
        setContent {
            HosannaSurface {
                Column {
                    FlatIconButtonSize.entries.forEach { size ->
                        FlatIconButton(testIcon(), size.name, {}, size = size)
                    }
                }
            }
        }
        FlatIconButtonSize.entries.forEach { size ->
            val side = FlatIconButtonDefaults.metrics(size).side
            onNodeWithContentDescription(size.name).assertWidthIsEqualTo(side).assertHeightIsEqualTo(side)
        }
    }

    @Test
    fun `it is a named button that reports its click`() = runComposeUiTest {
        var clicks = 0
        setContent { HosannaSurface { FlatIconButton(testIcon(), "Edit", { clicks++ }) } }
        onNodeWithContentDescription("Edit")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assertIsEnabled()
            .performClick()
        waitForIdle()
        assertEquals(1, clicks)
    }

    @Test
    fun `a disabled one cannot be clicked`() = runComposeUiTest {
        var clicks = 0
        setContent { HosannaSurface { FlatIconButton(testIcon(), "Redo", { clicks++ }, enabled = false) } }
        onNodeWithContentDescription("Redo").assertIsNotEnabled().performClick()
        assertEquals(0, clicks)
    }

    @Test
    fun `focus that did not come from the keyboard draws nothing`() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent {
            HosannaSurface {
                Column {
                    FlatIconButton(testIcon(), "Rest", {})
                    val focused = remember { frozenSource(ButtonState.Focused) }
                    FlatIconButton(testIcon(), "Focused", {}, interactionSource = focused)
                }
            }
        }
        settle()
        val (rest, focused) = listOf("Rest", "Focused").map { name ->
            val pixels = onNodeWithContentDescription(name).captureToImage().toPixelMap()
            IntArray(pixels.width * pixels.height) { pixels.buffer[it] }
        }
        assertContentEquals(rest, focused)
    }
}
