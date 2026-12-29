@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.sharedui.composables

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import org.churchpresenter.theme.ChurchPresenterTheme
import org.churchpresenter.theme.ThemeMode
import kotlin.test.Test
import kotlin.test.assertEquals

class OrderShownToggleTest {

    @Test
    fun `an eye hides or shows its entry, and the last one shown cannot be hidden`() = runComposeUiTest {
        val toggled = mutableListOf<Pair<String, Boolean>>()
        val shown = OrderShown("On screen", "hint") { key, on -> toggled += key to on }
        setContent {
            ChurchPresenterTheme(themeMode = ThemeMode.LIGHT) {
                Column {
                    OrderShownToggle(OrderEntry("a", "English"), OrderRowEye(shown, canHide = true))
                    OrderShownToggle(OrderEntry("b", "Russian", shown = false), OrderRowEye(shown, canHide = false))
                    OrderShownToggle(OrderEntry("c", "German"), OrderRowEye(shown, canHide = false))
                }
            }
        }
        onNodeWithContentDescription("On screen: English").performClick()
        onNodeWithContentDescription("On screen: Russian").performClick()
        onNodeWithContentDescription("On screen: German").assertIsNotEnabled()
        waitForIdle()
        assertEquals(listOf("a" to false, "b" to true), toggled)
    }
}
