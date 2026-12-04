@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.sharedui.composables

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import org.churchpresenter.core.models.text.TextBackdrop
import org.churchpresenter.theme.ChurchPresenterTheme
import org.churchpresenter.theme.ThemeMode
import kotlin.test.Test

/**
 * The components whose size or color defaults to a theme token, recomposed with the default left
 * alone and under a theme that changes beneath them.
 */
class ThemeDefaultsRecomposeTest {

    @Test
    fun `defaults from the theme survive new values and a new theme`() = runComposeUiTest {
        var generation by mutableIntStateOf(0)
        var mode by mutableStateOf(ThemeMode.LIGHT)
        setContent {
            val gen = generation
            ChurchPresenterTheme(themeMode = mode) {
                Column {
                    SegmentedButton(listOf(SegmentedButtonItem(0, "Segment $gen")), 0, {})
                    MetronomeDot(bpm = gen, active = false, modifier = Modifier.testTag("dot"))
                    TextBackdropChip(TextBackdrop(), Color.Gray, Color.Black, label = "Chip $gen")
                }
            }
        }
        repeat(3) {
            generation++
            mode = if (mode == ThemeMode.LIGHT) ThemeMode.DARK else ThemeMode.LIGHT
            waitForIdle()
        }
        onNodeWithText("Segment 3").assertExists()
        onNodeWithText("Chip 3").assertExists()
        onAllNodesWithTag("dot").assertCountEquals(1)
    }
}
