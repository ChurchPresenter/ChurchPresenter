@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.hosanna.composables.navigation

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.testing.HosannaSurface
import org.churchpresenter.hosanna.composables.text.Text
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TabRowTest {

    @Test
    fun `tabs share the width, read as tabs and open on a click`() = runComposeUiTest {
        var open by mutableStateOf(0)
        setContent {
            HosannaSurface { TabRow(listOf("Songs", "Bible"), open, { open = it }, Modifier.width(300.dp)) }
        }
        onNodeWithText("Songs").assertIsSelected().assertWidthIsEqualTo(150.dp)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
        onNodeWithText("Bible").assertIsNotSelected().performClick()
        waitForIdle()
        assertEquals(1, open)
        onNodeWithText("Bible").assertIsSelected()
    }

    @Test
    fun `a strip's tab opens on a click and the line under it takes no height`() = runComposeUiTest {
        var open by mutableStateOf(0)
        var line by mutableStateOf(false)
        setContent {
            HosannaSurface {
                ScrollableTabStrip(ScrollState(0), Modifier.testTag("strip"), divider = line) {
                    listOf("One", "Two").forEachIndexed { index, name ->
                        ScrollTab(open == index, { open = index }, Modifier.width(80.dp)) { Text(name) }
                    }
                }
            }
        }
        onNodeWithTag("strip").assertHeightIsEqualTo(48.dp)
        line = true
        onNodeWithTag("strip").assertHeightIsEqualTo(48.dp)
        onNodeWithText("Two").performClick()
        waitForIdle()
        assertEquals(1, open)
        onNodeWithText("Two").assertIsSelected()
    }

    @Test
    fun `a picked tab is scrolled to the middle of the strip, and not chased after`() = runComposeUiTest {
        val scroll = ScrollState(0)
        var open by mutableStateOf(0)
        var width by mutableStateOf(240)
        setContent {
            HosannaSurface {
                Box(Modifier.width(width.dp)) {
                    ScrollableTabStrip(scroll) {
                        repeat(10) { index -> ScrollTab(open == index, {}, Modifier.width(80.dp)) { Text("$index") } }
                    }
                }
            }
        }
        waitForIdle()
        assertEquals(0, scroll.value)
        open = 5
        waitForIdle()
        val middle = scroll.value
        // Tab 5 starts at 400dp; centred in 240dp it leaves 80dp either side.
        assertTrue(middle > 0)
        assertEquals(with(density) { 320.dp.roundToPx() }, middle)
        width = 300
        waitForIdle()
        assertEquals(middle, scroll.value)
    }
}
