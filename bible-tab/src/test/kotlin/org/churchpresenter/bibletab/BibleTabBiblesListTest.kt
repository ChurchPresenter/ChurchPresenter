@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.bibletab

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The Bibles list on the Bible tab: off until the setting turns it on, and what a click or a
 * double-click on a Bible in it does to the translation stack and to what is live.
 */
class BibleTabBiblesListTest {

    private val other = bibleFixture.replace("Test Bible", "Other Bible")

    private fun ComposeUiTest.listed(text: String) =
        onAllNodes(hasText(text)).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()

    private fun ComposeUiTest.awaitList() = waitUntil(timeoutMillis = LIST_TIMEOUT_MS) { listed("Other Bible") }

    private fun ComposeUiTest.clickWindow() {
        mainClock.advanceTimeBy(CLICK_WINDOW_MS)
        waitForIdle()
    }

    @Test
    fun `the list is not drawn until it is asked for`() = bibleTab(modules = mapOf("other.spb" to other)) { _, _ ->
        assertFalse(listed("Other Bible"))
    }

    @Test
    fun `with the setting on every installed Bible is listed`() =
        bibleTab(modules = mapOf("other.spb" to other), showBibleList = true) { _, _ ->
            awaitList()
            assertTrue(listed("Other Bible"))
            assertTrue(listed("Test Bible"))
        }

    @Test
    fun `a click on a Bible not in the stack puts it in the primary place`() =
        bibleTab(modules = mapOf("other.spb" to other), showBibleList = true) { _, reports ->
            awaitList()
            onNodeWithText("Other Bible").performClick()
            clickWindow()

            val stack = reports.settingsAfterChange?.bibleSettings?.translationList()?.map { it.fileName }
            assertEquals("other.spb", stack?.first())
        }

    @Test
    fun `a click on the Bible already in the place changes nothing`() =
        bibleTab(modules = mapOf("other.spb" to other), showBibleList = true) { _, reports ->
            awaitList()
            onNodeWithText("Test Bible").performClick()
            clickWindow()

            assertEquals(0, reports.settingsChanges)
        }

    @Test
    fun `a double-click on the Bible already in the place takes the selected verse live`() =
        bibleTab(modules = mapOf("other.spb" to other), showBibleList = true) { vm, reports ->
            awaitList()
            onNodeWithText("3. And God said, Let there be light.").performClick()
            waitForIdle()
            onNodeWithText("Test Bible").performTouchInput { doubleClick() }
            clickWindow()

            assertEquals(1, vm.history.size, "the verse went live and left its entry in the history")
            assertEquals(0, reports.settingsChanges)
        }

    @Test
    fun `a double-click on another Bible changes the stack and follows it live`() =
        bibleTab(modules = mapOf("other.spb" to other), showBibleList = true) { _, reports ->
            awaitList()
            onNodeWithText("Other Bible").performTouchInput { doubleClick() }
            clickWindow()

            assertEquals(
                "other.spb",
                reports.settingsAfterChange?.bibleSettings?.translationList()?.first()?.fileName,
            )
        }

    private companion object {
        const val CLICK_WINDOW_MS = 500L
        const val LIST_TIMEOUT_MS = 10_000L
    }
}
