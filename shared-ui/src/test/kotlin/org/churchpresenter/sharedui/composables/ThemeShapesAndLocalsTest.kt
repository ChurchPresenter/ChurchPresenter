@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.sharedui.composables

import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import org.churchpresenter.sharedui.guide.LocalWickCorner
import org.churchpresenter.sharedui.utils.LocalSimulateMissingOutputs
import org.churchpresenter.theme.DefaultAppShapes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/** The Bible lists draw with the theme's shapes, and a window with no overrides reads the plain defaults. */
class ThemeShapesAndLocalsTest {

    @Test
    fun `the Bible lists use the theme's feature, row and card shapes`() {
        assertEquals(DefaultAppShapes.feature, BibleListCardShape)
        assertEquals(DefaultAppShapes.row, BibleListRowShape)
        assertEquals(DefaultAppShapes.card, BibleVerseRowShape)
    }

    @Test
    fun `outside a window nothing simulates a missing output and no corner is drawn`() = runDesktopComposeUiTest {
        var simulated = true
        var corner: Any? = Unit
        setContent {
            simulated = LocalSimulateMissingOutputs.current
            corner = LocalWickCorner.current
        }
        waitForIdle()

        assertFalse(simulated)
        assertNull(corner)
    }
}
