@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.hosanna.composables.surface

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.testing.HosannaSurface
import kotlin.test.Test
import kotlin.test.assertEquals

class DividerTest {

    @Test
    fun `a divider spans the way it runs and is as thick as asked`() = runComposeUiTest {
        setContent {
            HosannaSurface {
                Box(Modifier.size(100.dp, 40.dp)) {
                    HorizontalDivider(Modifier.testTag("across"), thickness = 2.dp, color = Color.Red)
                }
                Box(Modifier.size(100.dp, 40.dp)) { VerticalDivider(Modifier.testTag("down")) }
            }
        }
        onNodeWithTag("across").assertWidthIsEqualTo(100.dp).assertHeightIsEqualTo(2.dp)
        onNodeWithTag("down").assertWidthIsEqualTo(1.dp).assertHeightIsEqualTo(40.dp)
        assertEquals(Color.Red, onNodeWithTag("across").captureToImage().toPixelMap()[5, 0])
    }
}
