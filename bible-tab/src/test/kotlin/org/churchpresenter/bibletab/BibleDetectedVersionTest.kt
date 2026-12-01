@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.bibletab

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import org.churchpresenter.sharedui.testing.showsExactly
import org.json.JSONObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BibleDetectedVersionTest {

    private val title = "Likely Bible version"

    private fun label(json: String) = versionLabel(JSONObject(json), "version", "shares")

    @Test
    fun `each name is followed by its percentage`() {
        assertEquals("KJV 55% / UKJV 18%", label("""{"version":"KJV / UKJV","shares":[55,18]}"""))
    }

    @Test
    fun `names without a percentage for every one are shown alone`() {
        assertEquals("KJV / UKJV", label("""{"version":"KJV / UKJV"}"""))
        assertEquals("KJV / UKJV", label("""{"version":"KJV / UKJV","shares":[55]}"""))
        assertEquals("KJV", label("""{"version":"KJV","shares":[]}"""))
    }

    @Test
    fun `no name is no label`() {
        assertNull(label("""{"version":null,"shares":[]}"""))
        assertNull(label("""{"version":""}"""))
        assertNull(label("{}"))
    }

    @Test
    fun `a label comes apart into names and percentages`() {
        assertEquals(
            listOf(VersionGuess("KJV", 55), VersionGuess("UKJV", null), VersionGuess("Young's Literal", 3)),
            versionGuesses("KJV 55% / UKJV / Young's Literal 3%"),
        )
    }

    private fun shown(label: String, block: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { MaterialTheme { Row { DetectedVersion(label) } } }
        block()
    }

    @Test
    fun `the pill names the likeliest and counts the rest`() {
        shown("NASB 48% / ESV 17% / KJV 11%") {
            assertTrue(showsExactly("NASB +2"))
            assertFalse(showsExactly(title))
        }
        shown("NASB 86%") { assertTrue(showsExactly("NASB")) }
    }

    @Test
    fun `pressing the pill lists every version with its percentage`() =
        shown("NASB 48% / ESV 17% / KJV 0%") {
            onNodeWithText("NASB +2").performClick()
            waitForIdle()

            for (text in listOf(title, "NASB", "48%", "ESV", "17%", "KJV", "<1%", "Esc to close")) {
                assertTrue(showsExactly(text), text)
            }
        }

    @Test
    fun `the close button closes the list`() = shown("KJV 55% / UKJV 45%") {
        onNodeWithText("KJV +1").performClick()
        waitForIdle()
        onNodeWithContentDescription("Close").performClick()
        waitForIdle()

        assertFalse(showsExactly(title))
    }

    @Test
    fun `Escape closes the list as soon as it opens`() = shown("KJV 55% / UKJV 45%") {
        onNodeWithText("KJV +1").performClick()
        waitForIdle()
        // The pill keeps focus in its own window; the popup's is the other one.
        onAllNodes(isFocused()).filterToOne(!hasText("KJV +1")).performKeyInput { pressKey(Key.Escape) }
        waitForIdle()

        assertFalse(showsExactly(title))
    }
}
