@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.dialogs

import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import org.churchpresenter.sharedui.composables.cpColorToHex
import org.churchpresenter.settings.CustomThemeColors
import org.churchpresenter.settings.ListRowSpacing
import org.churchpresenter.theme.ChurchPresenterTheme
import org.churchpresenter.theme.ThemeMode
import org.churchpresenter.theme.UI_SCALES
import kotlin.math.roundToInt
import org.churchpresenter.theme.customColorScheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The Customize Theme window: every control, and what Apply, OK, Cancel and Reset each hand back.
 *
 * `CustomizeThemeDialog` opens a `DialogWindow`, which cannot be composed headless, so these drive
 * `CustomizeThemeContent` — the window's whole body. The window call, its size and the density it
 * reads are what remain uncovered; its size is held by `DialogViewportTest`.
 */
class CustomizeThemeContentTest {

    private class Result {
        val applied = mutableListOf<ThemeCustomizationChoice>()
        var dismissed = 0
    }

    private val initial = ThemeCustomizationChoice(
        useCustomColors = true,
        accentHex = "#3F7FBF",
        dark = true,
        fontFamily = "",
        fontScale = 1f,
    )

    private fun content(
        start: ThemeCustomizationChoice = initial,
        maxUiScale: Float? = null,
        block: ComposeUiTest.(Result) -> Unit,
    ) = runComposeUiTest {
        val result = Result()
        setContent {
            ChurchPresenterTheme(ThemeMode.DARK) {
                Box(Modifier.size(CUSTOMIZE_THEME_DIALOG_WIDTH, CUSTOMIZE_THEME_DIALOG_HEIGHT)) {
                    val density = LocalDensity.current
                    val apply: (ThemeCustomizationChoice) -> Unit = { result.applied += it }
                    val dismiss: () -> Unit = { result.dismissed++ }
                    // Without a screen limit the window's own default applies, as it does in the app.
                    if (maxUiScale == null) {
                        CustomizeThemeContent(ThemeMode.OCEAN, start, density, apply, dismiss)
                    } else {
                        CustomizeThemeContent(ThemeMode.OCEAN, start, density, apply, dismiss, maxUiScale)
                    }
                }
            }
        }
        waitForIdle()
        block(result)
    }

    private fun ComposeUiTest.click(text: String) {
        val node = onAllNodes(hasText(text) and hasClickAction()).onFirst()
        // The footer is outside the scrolling body, so only what can scroll is scrolled to.
        runCatching { node.performScrollTo() }
        // The press itself goes through the node's click action, not a pointer at its centre: a segment
        // the host's fonts push past the dialog's edge has no on-screen centre to press.
        node.performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private fun ComposeUiTest.typeColor(showingHex: String, hex: String) {
        onAllNodes(hasSetTextAction() and hasText(showingHex, ignoreCase = true)).onFirst()
            .performScrollTo().performTextReplacement(hex)
        waitForIdle()
    }

    private fun ComposeUiTest.colorField(showingHex: String) =
        onAllNodes(hasText(showingHex, ignoreCase = true)).onFirst()

    // ── The buttons ─────────────────────────────────────────────────────────────

    @Test
    fun `apply hands back the draft and leaves the window open`() = content { result ->
        click("Light")
        click("Apply")

        assertEquals(listOf(initial.copy(dark = false)), result.applied)
        assertEquals(0, result.dismissed)
    }

    @Test
    fun `the base can go back to dark`() = content(initial.copy(dark = false)) { result ->
        click("Dark")
        click("Apply")

        assertEquals(listOf(initial), result.applied)
    }

    @Test
    fun `ok applies and closes`() = content { result ->
        click("OK")

        assertEquals(listOf(initial), result.applied)
        assertEquals(1, result.dismissed)
    }

    @Test
    fun `cancel closes without applying anything`() = content { result ->
        click("Large")
        click("Cancel")

        assertEquals(emptyList(), result.applied)
        assertEquals(1, result.dismissed)
    }

    @Test
    fun `reset puts every choice back to its default, keeping the switch`() = content(
        initial.copy(
            accentHex = "#AA3355",
            dark = false,
            colors = CustomThemeColors(warning = "#E0A020"),
            fontFamily = "Serif",
            fontScale = 1.3f,
            uiScale = 1.5f,
            rowSpacing = ListRowSpacing.THINNER,
        ),
    ) { result ->
        click("Reset to defaults")
        click("Apply")

        assertEquals(listOf(defaultChoice(useCustomColors = true)), result.applied)
    }

    // ── Colours ─────────────────────────────────────────────────────────────────

    @Test
    fun `turning custom colours off is handed back, and leaves the colours as they were`() = content { result ->
        onAllNodes(isToggleable()).onFirst().performClick()
        waitForIdle()
        // With the switch off the colour controls are disabled.
        colorField("#3F7FBF").assertIsNotEnabled()
        click("Apply")

        assertEquals(listOf(initial.copy(useCustomColors = false)), result.applied)
    }

    @Test
    fun `a picked accent is handed back`() = content { result ->
        typeColor("#3F7FBF", "#AA3355")
        click("Apply")

        assertEquals("#AA3355", result.applied.single().accentHex)
    }

    @Test
    fun `every optional colour starts on auto, showing the colour it will paint with`() = content { _ ->
        assertEquals(7, onAllNodes(hasText("Auto")).fetchSemanticsNodes().size)
        // The error box shows the derived error colour, not a blank.
        val derived = cpColorToHex(customColorScheme(initial.toCustomization()).error)
        onAllNodes(hasText(derived)).onFirst().assertExists()
    }

    @Test
    fun `a colour picked in the grid is handed back on its own role`() = content { result ->
        typeColor(cpColorToHex(customColorScheme(initial.toCustomization()).error), "#D02040")
        click("Apply")

        assertEquals(CustomThemeColors(error = "#D02040"), result.applied.single().colors)
    }

    @Test
    fun `a set colour can go back to auto`() = content(initial.copy(colors = CustomThemeColors(warning = "#E0A020"))) {
            result ->
        assertEquals(6, onAllNodes(hasText("Auto")).fetchSemanticsNodes().size)
        onNodeWithText("Reset to auto").performClick()
        waitForIdle()
        click("Apply")

        assertEquals(CustomThemeColors(), result.applied.single().colors)
    }

    // ── Font and size ───────────────────────────────────────────────────────────

    @Test
    fun `every text size is offered and the chosen one is handed back`() = content { result ->
        listOf("Small" to 0.9f, "Default" to 1f, "Large" to 1.15f, "Extra large" to 1.3f).forEach { (label, scale) ->
            click(label)
            click("Apply")
            assertEquals(scale, result.applied.last().fontScale, label)
        }
    }

    @Test
    fun `every interface size is offered and the chosen one is handed back`() = content { result ->
        UI_SCALES.forEach { scale ->
            click("${(scale * 100).roundToInt()}%")
            click("Apply")
            assertEquals(scale, result.applied.last().uiScale, "$scale")
        }
    }

    @Test
    fun `sizes past what the main window's screen can take are not offered`() = content(maxUiScale = 1.25f) { _ ->
        onNodeWithText("125%").assertExists()
        onNodeWithText("150%").assertDoesNotExist()
        onNodeWithText("200%").assertDoesNotExist()
    }

    @Test
    fun `every margin is offered and the chosen one is handed back`() = content { result ->
        listOf("Thinner" to ListRowSpacing.THINNER, "Thin" to ListRowSpacing.THIN, "Normal" to ListRowSpacing.NORMAL)
            .forEach { (label, spacing) ->
                click(label)
                click("Apply")
                assertEquals(spacing, result.applied.last().rowSpacing, label)
            }
    }

    @Test
    fun `the preview's rows follow the margin being chosen, before it is applied`() = content { result ->
        fun songTextLeft() = onAllNodes(hasText("How Great Thou Art")).onFirst().getUnclippedBoundsInRoot().left

        val normal = songTextLeft()
        click("Thinner")
        val thinner = songTextLeft()

        assertTrue(thinner < normal, "the row's text moves in as its padding shrinks: $normal -> $thinner")
        assertTrue(result.applied.isEmpty(), "and nothing was applied to get there")
    }

    @Test
    fun `use default clears a chosen font`() = content(initial.copy(fontFamily = "Serif")) { result ->
        click("Use default")
        click("Apply")

        assertEquals("", result.applied.single().fontFamily)
    }

    @Test
    fun `the platform font is shown by name when none is chosen`() = content { _ ->
        onAllNodes(hasText("System default")).onFirst().assertExists()
    }

    // ── Preview ─────────────────────────────────────────────────────────────────

    @Test
    fun `the preview draws a selected row, the buttons and the three statuses`() = content { _ ->
        listOf("Amazing Grace", "How Great Thou Art", "Go Live", "Connected", "Connecting", "Failed").forEach {
            onAllNodes(hasText(it)).onFirst().assertExists()
        }
    }

    @Test
    fun `a color field's pick is stored as upper-case hex, and no color as auto`() {
        assertEquals("#AA3355", hexOf(Color(0xFFAA3355)))
        assertEquals("", hexOf(null))
    }
}
