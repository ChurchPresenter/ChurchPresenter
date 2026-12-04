@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.hosanna.composables.icon

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.testing.HosannaSurface
import org.churchpresenter.hosanna.composables.testing.testIcon
import kotlin.test.Test
import kotlin.test.assertEquals

class IconTest {

    @Test
    fun `a named icon reads as an image and takes its picture's size`() = runComposeUiTest {
        setContent { HosannaSurface { Icon(testIcon(), "Screen") } }
        onNodeWithContentDescription("Screen")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Image))
            .assertWidthIsEqualTo(16.dp)
    }

    @Test
    fun `a picture with no size of its own is 24dp, and an unnamed icon is silent`() = runComposeUiTest {
        setContent { HosannaSurface { Icon(ColorPainter(Color.Red), null, Modifier.testTag("flat")) } }
        onNodeWithTag("flat").assertWidthIsEqualTo(24.dp).assertHeightIsEqualTo(24.dp)
        onNodeWithTag("flat").assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
    }

    @Test
    fun `the tint colors the picture, and unspecified leaves its own`() = runComposeUiTest {
        setContent {
            HosannaSurface {
                Column {
                    Icon(ColorPainter(Color.Red), null, Modifier.testTag("tinted"), tint = Color.Blue)
                    Icon(ColorPainter(Color.Red), null, Modifier.testTag("own"), tint = Color.Unspecified)
                }
            }
        }
        assertEquals(Color.Blue, onNodeWithTag("tinted").captureToImage().toPixelMap()[4, 4])
        assertEquals(Color.Red, onNodeWithTag("own").captureToImage().toPixelMap()[4, 4])
    }

    @Test
    fun `a vector picture is drawn at its size`() = runComposeUiTest {
        val square = ImageVector.Builder(
            defaultWidth = 12.dp,
            defaultHeight = 12.dp,
            viewportWidth = 12f,
            viewportHeight = 12f,
        ).build()
        setContent { HosannaSurface { Icon(square, "Square") } }
        onNodeWithContentDescription("Square").assertWidthIsEqualTo(12.dp)
    }
}
