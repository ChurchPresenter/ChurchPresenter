@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.app.churchpresenter.tabs

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.churchpresenter.settings.PanelLayout
import org.churchpresenter.sharedui.models.Tabs
import kotlin.test.Test
import kotlin.test.assertEquals

/** The Custom Layout tab: panels are added one at a time from the Add panel menu, and closed from their bars. */
class CustomLayoutTabTest {

    @Test
    fun `a panel added from the menu is drawn, and closing it empties the layout again`() = runComposeUiTest {
        var layout by mutableStateOf(PanelLayout())
        setContent {
            MaterialTheme {
                Box(Modifier.size(900.dp, 500.dp)) {
                    val placed = layout.columns.flatten().map(Tabs::valueOf)
                    CustomLayoutTab(
                        placed = placed,
                        offered = listOf(Tabs.BIBLE, Tabs.SONGS) - placed.toSet(),
                        layout = layout,
                        onLayoutChange = { layout = it },
                        panelContent = { tab -> Text("content of ${tab.name}") },
                    )
                }
            }
        }
        onNodeWithText("Build your own workspace", substring = true).assertExists()

        onNodeWithTag("custom_layout_add").performClick()
        waitForIdle()
        onNode(hasText("Songs") and hasClickAction()).performClick()
        waitForIdle()

        assertEquals(listOf(listOf("SONGS")), layout.columns)
        onNodeWithText("content of SONGS").assertExists()

        onNode(hasContentDescription("Remove Songs from this layout")).performClick()
        waitForIdle()
        assertEquals(PanelLayout(), layout)
        onNodeWithText("Build your own workspace", substring = true).assertExists()
    }
}
