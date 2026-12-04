@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.hosanna.composables.selection

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.testing.HosannaSurface
import kotlin.test.Test

class MinimumTouchTargetTest {

    @Test
    fun `a small control takes the room of one that can be pressed`() = runComposeUiTest {
        setContent {
            HosannaSurface {
                Box(Modifier.testTag("room").minimumTouchTarget()) { Box(Modifier.size(10.dp)) }
            }
        }
        onNodeWithTag("room").assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp)
    }
}
