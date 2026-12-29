@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.profiles

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.SemanticsNodeInteractionCollection
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import kotlin.test.assertEquals

/**
 * Helpers for driving the colour fields, shared by the settings-tab test classes.
 *
 * A colour field is a text field showing its value as a `#RRGGBB` string; typing another one sets it.
 * Fields are found by the colour they display, so a test that drives one gives it a value in the
 * fixture that no other field on the tab holds.
 */

/** Every colour field on screen. */
fun ComposeUiTest.colorFields(): SemanticsNodeInteractionCollection =
    onAllNodes(hasSetTextAction() and hasText("#", substring = true))

/** Asserts some colour field on screen is displaying [hex], whatever case it was stored in. */
fun ComposeUiTest.assertColorFieldShows(hex: String, what: String) {
    onAllNodes(hasSetTextAction() and hasText(hex, ignoreCase = true))
        .firstOrFail("$what must display $hex")
        .assertExists("$what must display $hex")
}

/** Types [toHex] into the colour field showing [fromHex] -- the whole round trip. */
fun ComposeUiTest.recolor(fromHex: String, toHex: String) {
    fun showingOldColour() = onAllNodes(hasSetTextAction() and hasText(fromHex, ignoreCase = true))
        .fetchSemanticsNodes(atLeastOneRootRequired = false).size
    val before = showingOldColour()
    onAllNodes(hasSetTextAction() and hasText(fromHex, ignoreCase = true))
        .firstOrFail("no colour field is showing $fromHex")
        .performScrollTo()
        .performTextReplacement(toHex)
    waitForIdle()
    assertColorFieldShows(toHex, "the colour field just edited")
    // Counted rather than asserted absent: several controls share a default colour, and only the
    // one that was edited should have stopped showing it.
    assertEquals(before - 1, showingOldColour(), "one fewer field must show $fromHex after the edit")
}

private fun SemanticsNodeInteractionCollection.firstOrFail(message: String): SemanticsNodeInteraction {
    check(fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()) { message }
    return get(0)
}
