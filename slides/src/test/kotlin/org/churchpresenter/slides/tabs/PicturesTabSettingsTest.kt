@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.slides.tabs

import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.requestFocus
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.core.models.presentation.AnimationType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.churchpresenter.sharedui.testing.showsContainingText

/**
 * The slideshow settings on the Pictures tab: how long each image is held, how long the transition
 * takes, and which transition it is.
 *
 * Each of these lives in two places at once — the view model drives the slideshow now, and the
 * settings are persisted by the host for next time — so every test checks both, because a control
 * that updates only one of them either fails to take effect or silently forgets itself on restart.
 *
 * See `PicturesTabTestSupport.kt` for the harness.
 */
class PicturesTabSettingsTest {

    @Test
    fun `the current interval and transition are shown before anything is changed`() =
        picturesTab { _, _ ->
            // The shipped defaults: hold for 5s, transition over 500ms.
            intervalField().assertTextEquals("5")
            transitionField().assertTextEquals("500")
            assertTrue(showsContainingText("ANIMATION TYPE:Crossfade"), "the transition style")
        }

    @Test
    fun `typing an interval applies it now and asks for it to be remembered`() =
        picturesTab { vm, reports ->
            intervalField().performTextReplacement("12")
            waitForIdle()

            assertEquals(12f, vm.autoScrollInterval, "the running slideshow picks it up")
            assertEquals(
                12f,
                reports.settingsAfterChange?.pictureSettings?.autoScrollInterval,
                "and the host is asked to store it",
            )
        }

    @Test
    fun `the arrows step the interval by a second`() = picturesTab { vm, _ ->
        onNodeWithContentDescription("Decrease Interval (s)").performClick()
        waitForIdle()
        assertEquals(4f, vm.autoScrollInterval)

        onNodeWithContentDescription("Increase Interval (s)").performClick()
        onNodeWithContentDescription("Increase Interval (s)").performClick()
        waitForIdle()
        assertEquals(6f, vm.autoScrollInterval)
    }

    @Test
    fun `an interval past the maximum is brought back to it on leaving the field`() =
        picturesTab { vm, _ ->
            intervalField().performTextReplacement("300")
            waitForIdle()
            assertEquals(5f, vm.autoScrollInterval, "a typo never parks the slideshow while it is typed")

            transitionField().requestFocus()
            waitForIdle()
            assertEquals(30f, vm.autoScrollInterval)
            intervalField().assertTextEquals("30")
        }

    @Test
    fun `text that is not a number leaves the interval alone`() = picturesTab { vm, reports ->
        intervalField().performTextReplacement("soon")
        transitionField().requestFocus()
        waitForIdle()

        assertEquals(5f, vm.autoScrollInterval, "the slideshow keeps running as it was")
        assertNull(reports.settingsAfterChange, "and nothing is persisted")
    }

    @Test
    fun `typing a transition duration applies it and asks for it to be remembered`() =
        picturesTab { vm, reports ->
            transitionField().performTextReplacement("900")
            waitForIdle()

            assertEquals(900f, vm.transitionDuration)
            assertEquals(900f, reports.settingsAfterChange?.pictureSettings?.transitionDuration)
        }

    @Test
    fun `the arrows step the transition by fifty milliseconds`() = picturesTab { vm, reports ->
        onNodeWithContentDescription("Increase Transition (ms)").performClick()
        waitForIdle()

        assertEquals(550f, vm.transitionDuration)
        assertEquals(550f, reports.settingsAfterChange?.pictureSettings?.transitionDuration)
    }

    @Test
    fun `choosing an animation applies it and asks for it to be remembered`() =
        picturesTab { vm, reports ->
            openAnimationDropdown()
            onNodeWithText("Slide Left").performClick()
            waitForIdle()

            assertEquals(AnimationType.SLIDE_LEFT, vm.animationType)
            assertEquals(
                Constants.ANIMATION_SLIDE_LEFT,
                reports.settingsAfterChange?.pictureSettings?.animationType,
                "stored as the constant, not as the translated label",
            )
        }

    @Test
    fun `turning the animation off is a choice like any other`() = picturesTab { vm, reports ->
        // "None" has to round-trip as a real value rather than as an absent one, or the setting
        // reads as "never configured" and the default crossfade comes back.
        openAnimationDropdown()
        onNodeWithText("None").performClick()
        waitForIdle()

        assertEquals(AnimationType.NONE, vm.animationType)
        assertEquals(
            Constants.ANIMATION_NONE,
            reports.settingsAfterChange?.pictureSettings?.animationType,
        )
    }

    @Test
    fun `choosing Fade applies it and asks for it to be remembered`() = picturesTab { vm, reports ->
        openAnimationDropdown()
        onNodeWithText("Fade").performClick()
        waitForIdle()

        assertEquals(AnimationType.FADE, vm.animationType)
        assertEquals(Constants.ANIMATION_FADE, reports.settingsAfterChange?.pictureSettings?.animationType)
    }

    @Test
    fun `choosing Slide Right applies it and asks for it to be remembered`() = picturesTab { vm, reports ->
        openAnimationDropdown()
        onNodeWithText("Slide Right").performClick()
        waitForIdle()

        assertEquals(AnimationType.SLIDE_RIGHT, vm.animationType)
        assertEquals(Constants.ANIMATION_SLIDE_RIGHT, reports.settingsAfterChange?.pictureSettings?.animationType)
    }
}
