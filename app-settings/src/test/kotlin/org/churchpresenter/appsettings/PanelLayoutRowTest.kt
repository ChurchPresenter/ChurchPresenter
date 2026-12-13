@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.appsettings

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import org.churchpresenter.settings.PanelLayoutStyle
import kotlin.test.Test
import kotlin.test.assertEquals

/** The column layout row on the System page: the style switch, and a reset for each tab's columns. */
class PanelLayoutRowTest {

    @Test
    fun `the switch picks the style and each reset asks for its own tab only`() = runComposeUiTest {
        var style by mutableStateOf(PanelLayoutStyle.SIMPLE)
        val resets = mutableListOf<String>()
        setContent {
            MaterialTheme {
                Column {
                    PanelLayoutRow(style = style, onStyleChange = { style = it })
                    ResetColumnsRow(onResetBible = { resets += "bible" }, onResetSongs = { resets += "songs" })
                }
            }
        }

        onNode(hasText("Docking") and hasClickAction()).performClick()
        waitForIdle()
        assertEquals(PanelLayoutStyle.DOCKING, style)
        onNode(hasText("Simple") and hasClickAction()).performClick()
        waitForIdle()
        assertEquals(PanelLayoutStyle.SIMPLE, style)

        onNode(hasText("Reset Bible columns") and hasClickAction()).performClick()
        onNode(hasText("Reset Songs columns") and hasClickAction()).performClick()
        waitForIdle()
        assertEquals(listOf("bible", "songs"), resets)
    }
}
