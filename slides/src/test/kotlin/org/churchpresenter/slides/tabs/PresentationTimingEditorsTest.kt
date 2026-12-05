@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.slides.tabs

import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.requestFocus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The Presentation tab's two timing fields: how long an auto-scrolling slide holds, and how long the
 * transition between slides takes. Each applies to the running deck at once and asks the host to
 * remember it.
 */
class PresentationTimingEditorsTest {

    @Test
    fun `the shipped defaults are shown`() = presentationTab { _, _ ->
        intervalField().assertTextEquals("5")
        transitionField().assertTextEquals("500")
    }

    @Test
    fun `typing an interval applies it now and asks for it to be remembered`() =
        presentationTab { vm, reports ->
            intervalField().performTextReplacement("12")
            waitForIdle()

            assertEquals(12f, vm.autoScrollInterval, "the running deck picks it up")
            assertEquals(12f, reports.settingsAfterChange?.presentationSettings?.autoScrollInterval)
        }

    @Test
    fun `typing a transition applies it now and asks for it to be remembered`() =
        presentationTab { vm, reports ->
            transitionField().performTextReplacement("800")
            waitForIdle()

            assertEquals(800f, vm.transitionDuration, "the running deck picks it up")
            assertEquals(800f, reports.settingsAfterChange?.presentationSettings?.transitionDuration)
        }

    @Test
    fun `the arrows step the interval by a second and the transition by fifty milliseconds`() =
        presentationTab { vm, reports ->
            onNodeWithContentDescription("Decrease Interval (s)").performClick()
            onNodeWithContentDescription("Increase Transition (ms)").performClick()
            waitForIdle()

            assertEquals(4f, vm.autoScrollInterval)
            assertEquals(550f, vm.transitionDuration)
            assertEquals(550f, reports.settingsAfterChange?.presentationSettings?.transitionDuration)
        }

    @Test
    fun `values out of range are brought inside it on leaving the field`() = presentationTab { vm, _ ->
        intervalField().performTextReplacement("999")
        transitionField().requestFocus()
        waitForIdle()
        assertEquals(30f, vm.autoScrollInterval)

        transitionField().performTextReplacement("1")
        intervalField().requestFocus()
        waitForIdle()
        assertEquals(100f, vm.transitionDuration)
    }

    @Test
    fun `text that is not a number changes nothing`() = presentationTab { vm, reports ->
        intervalField().performTextReplacement("abc")
        transitionField().requestFocus()
        waitForIdle()

        assertEquals(5f, vm.autoScrollInterval)
        assertNull(reports.settingsAfterChange)
    }
}
