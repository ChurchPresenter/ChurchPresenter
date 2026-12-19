@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.slides.tabs

import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.churchpresenter.core.models.presentation.AnimationType
import org.churchpresenter.settings.utils.Constants
import kotlin.test.Test
import kotlin.test.assertEquals

class PresentationTabPlaybackSettingsTest {

    // ── Loop button ───────────────────────────────────────────────────────────────

    @Test
    fun `the loop button starts on and toggles off`() = presentationTab { vm, _ ->
        assertEquals(true, vm.isLooping, "looping is on by default")

        onNodeWithContentDescription("Loop On").performClick()
        waitForIdle()

        assertEquals(false, vm.isLooping)
    }

    @Test
    fun `toggling loop persists the choice`() = presentationTab { vm, reports ->
        onNodeWithContentDescription("Loop On").performClick()
        waitForIdle()

        assertEquals(false, reports.settingsAfterChange?.presentationSettings?.isLooping)

        onNodeWithContentDescription("Loop Off").performClick()
        waitForIdle()

        assertEquals(true, vm.isLooping, "clicking again turns it back on")
        assertEquals(true, reports.settingsAfterChange?.presentationSettings?.isLooping)
    }

    // ── Animation type: every option besides Slide Left ─────────────────────────

    @Test
    fun `selecting Fade applies it now and asks for it to be remembered`() = presentationTab { vm, reports ->
        onNodeWithText("ANIMATION TYPE", substring = true).performClick()
        waitForIdle()
        onNodeWithText("Fade").performClick()
        waitForIdle()

        assertEquals(AnimationType.FADE, vm.animationType)
        assertEquals(Constants.ANIMATION_FADE, reports.settingsAfterChange?.presentationSettings?.animationType)
    }

    @Test
    fun `selecting Slide Right applies it now and asks for it to be remembered`() = presentationTab { vm, reports ->
        onNodeWithText("ANIMATION TYPE", substring = true).performClick()
        waitForIdle()
        onNodeWithText("Slide Right").performClick()
        waitForIdle()

        assertEquals(AnimationType.SLIDE_RIGHT, vm.animationType)
        assertEquals(Constants.ANIMATION_SLIDE_RIGHT, reports.settingsAfterChange?.presentationSettings?.animationType)
    }

    @Test
    fun `selecting None applies it now and asks for it to be remembered`() = presentationTab { vm, reports ->
        onNodeWithText("ANIMATION TYPE", substring = true).performClick()
        waitForIdle()
        onNodeWithText("None").performClick()
        waitForIdle()

        assertEquals(AnimationType.NONE, vm.animationType)
        assertEquals(Constants.ANIMATION_NONE, reports.settingsAfterChange?.presentationSettings?.animationType)
    }

    // ── Animation type: the label reflects the settings value on render ─────────

    @Test
    fun `Fade renders as the current animation label`() = presentationTab(
        settings =
            { it.copy(presentationSettings = it.presentationSettings.copy(animationType = Constants.ANIMATION_FADE)) },
    ) { _, _ ->
        onNodeWithText("Fade").assertExists()
    }

    @Test
    fun `Slide Left renders as the current animation label`() = presentationTab(
        settings =
            {
                it.copy(
                presentationSettings = it.presentationSettings.copy(animationType = Constants.ANIMATION_SLIDE_LEFT),
            )
            },
    ) { _, _ ->
        onNodeWithText("Slide Left").assertExists()
    }

    @Test
    fun `Slide Right renders as the current animation label`() = presentationTab(
        settings =
            {
                it.copy(
                presentationSettings = it.presentationSettings.copy(animationType = Constants.ANIMATION_SLIDE_RIGHT),
            )
            },
    ) { _, _ ->
        onNodeWithText("Slide Right").assertExists()
    }

    @Test
    fun `None renders as the current animation label`() = presentationTab(
        settings =
            { it.copy(presentationSettings = it.presentationSettings.copy(animationType = Constants.ANIMATION_NONE)) },
    ) { _, _ ->
        onNodeWithText("None").assertExists()
    }

    @Test
    fun `selecting Crossfade after another type applies it now and asks for it to be remembered`() = presentationTab(
        settings =
            { it.copy(presentationSettings = it.presentationSettings.copy(animationType = Constants.ANIMATION_FADE)) },
    ) { vm, reports ->
        onNodeWithText("ANIMATION TYPE", substring = true).performClick()
        waitForIdle()
        onNodeWithText("Crossfade").performClick()
        waitForIdle()

        assertEquals(AnimationType.CROSSFADE, vm.animationType)
        assertEquals(Constants.ANIMATION_CROSSFADE, reports.settingsAfterChange?.presentationSettings?.animationType)
    }
}
