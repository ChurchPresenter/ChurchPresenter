@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.sharedui.composables

import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.sharedui.guide.LocalWickPlace
import org.churchpresenter.sharedui.guide.WickPlace
import org.churchpresenter.theme.ChurchPresenterTheme
import org.churchpresenter.theme.LocalThemeCustomization
import org.churchpresenter.theme.ThemeMode
import kotlin.test.Test
import kotlin.test.assertEquals

/** The switch row's press, the row spacing's scaling and the defaults a composable reads outside a window. */
class SettingsRowDefaultsTest {

    @Test
    fun `pressing a switch row asks for the opposite of what it shows`() = runDesktopComposeUiTest {
        val asked = mutableListOf<Boolean>()
        setContent {
            ChurchPresenterTheme(themeMode = ThemeMode.LIGHT) {
                SettingSwitchRow(label = "Show captions", checked = false, onCheckedChange = { asked += it })
            }
        }

        onNodeWithText("Show captions").performClick()
        waitForIdle()

        assertEquals(listOf(true), asked)
    }

    @Test
    fun `a row's padding and span follow the Margin chosen in Customize Theme`() = runDesktopComposeUiTest {
        var pad = Dp.Unspecified
        var span = Dp.Unspecified
        var spacing = 0f
        setContent {
            ChurchPresenterTheme(themeMode = ThemeMode.LIGHT) {
                spacing = LocalThemeCustomization.current.rowSpacing
                pad = rowPad(10.dp)
                span = rowSpan(40.dp)
            }
        }
        waitForIdle()

        assertEquals(10.dp * spacing, pad)
        assertEquals(20.dp + (40.dp - 20.dp) * spacing, span)
    }

    @Test
    fun `a window that does not say where it is reads as another window`() = runDesktopComposeUiTest {
        var place: WickPlace? = null
        setContent { place = LocalWickPlace.current }
        waitForIdle()

        assertEquals(WickPlace.Other, place)
    }
}
