package org.churchpresenter.sharedui.composables

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import org.churchpresenter.theme.ChurchPresenterTheme
import org.churchpresenter.theme.ThemeMode
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class HexColorFieldTest {

    @Test
    fun `transparent reads as black at no opacity`() {
        assertEquals(Color(0x00000000), hexFieldColor("transparent"))
        assertEquals(Color(0x00000000), hexFieldColor("TRANSPARENT"))
    }

    @Test
    fun `hex reads as its color`() {
        assertEquals(Color(0xFF112233), hexFieldColor("#112233"))
        assertEquals(Color(0x80112233), hexFieldColor("#80112233"))
    }

    @Test
    fun `an opaque color is written as RGB`() {
        assertEquals("#112233", hexFieldHex(Color(0xFF112233), keepAlpha = true))
    }

    @Test
    fun `a see-through color keeps its alpha only where opacity is allowed`() {
        assertEquals("#80112233", hexFieldHex(Color(0x80112233), keepAlpha = true))
        assertEquals("#112233", hexFieldHex(Color(0x80112233), keepAlpha = false))
    }

    @Test
    fun `typing a color writes its hex`() = runComposeUiTest {
        var stored by mutableStateOf("#112233")
        setContent {
            ChurchPresenterTheme(themeMode = ThemeMode.LIGHT) { HexColorField("Fill", stored, { stored = it }) }
        }
        onNodeWithText("FILL").assertExists()
        onNode(hasSetTextAction() and hasText("#112233")).performTextReplacement("#445566")
        waitForIdle()
        assertEquals("#445566", stored)
    }

    @Test
    fun `with opacity allowed the opacity is shown and kept`() = runComposeUiTest {
        var stored by mutableStateOf("#80112233")
        setContent {
            ChurchPresenterTheme(themeMode = ThemeMode.LIGHT) {
                HexColorField("Fill", stored, { stored = it }, allowOpacity = true)
            }
        }
        onNodeWithText("50%").assertExists()
        onNode(hasSetTextAction() and hasText("#112233")).performTextReplacement("#445566")
        waitForIdle()
        assertEquals("#80445566", stored)
    }

    @Test
    fun `a color settled on is remembered as recent`() = runComposeUiTest {
        var stored by mutableStateOf("#112233")
        setContent {
            ChurchPresenterTheme(themeMode = ThemeMode.LIGHT) { HexColorField("Fill", stored, { stored = it }) }
        }
        onNode(hasSetTextAction() and hasText("#112233")).performTextReplacement("#0A1B2C")
        mainClock.advanceTimeBy(RECENT_WAIT)
        waitForIdle()
        assertEquals("#0A1B2C", RecentColors.colors.first())
    }

    private companion object {
        const val RECENT_WAIT = 2_000L
    }
}
