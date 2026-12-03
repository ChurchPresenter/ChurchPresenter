@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.dialogs

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals

class LogRetentionDialogTest {

    private class Result {
        val chosen = mutableListOf<Int>()
        var dismissed = 0
    }

    private val choices = listOf("30 days", "90 days", "180 days", "1 year", "Forever")

    private fun dialog(days: Int = 30, windowed: Boolean = false, block: ComposeUiTest.(Result) -> Unit) {
        val result = Result()
        runComposeUiTest {
            setContent {
                MaterialTheme {
                    if (windowed) {
                        LogRetentionDialog(days, { result.chosen += it }, { result.dismissed++ })
                    } else {
                        LogRetentionDialogContent(days, { result.chosen += it }, { result.dismissed++ })
                    }
                }
            }
            waitForIdle()
            block(result)
        }
    }

    @Test
    fun `only the saved choice is marked`() = dialog(days = 365) {
        onNodeWithText("1 year").assertIsSelected()
        for (other in choices - "1 year") onNodeWithText(other).assertIsNotSelected()
    }

    @Test
    fun `each choice reports its number of days, forever as zero`() = dialog { result ->
        for (choice in choices) onNodeWithText(choice).performClick()
        waitForIdle()

        assertEquals(listOf(30, 90, 180, 365, 0), result.chosen)
        assertEquals(0, result.dismissed)
    }

    @Test
    fun `the close button closes it`() = dialog { result ->
        onNodeWithContentDescription("Close").performClick()
        waitForIdle()

        assertEquals(1, result.dismissed)
    }

    @Test
    fun `Escape closes it as soon as it opens`() = dialog { result ->
        onNode(isFocused()).performKeyInput { pressKey(Key.Escape) }
        waitForIdle()

        assertEquals(1, result.dismissed)
    }

    @Test
    fun `a key other than Escape leaves it open`() = dialog { result ->
        onNode(isFocused()).performKeyInput { pressKey(Key.A) }
        waitForIdle()

        assertEquals(0, result.dismissed)
    }

    @Test
    fun `the dialog window shows the same sheet`() = dialog(days = 90, windowed = true) { result ->
        onNodeWithText("90 days").assertIsSelected()
        onNodeWithText("Forever").performClick()
        waitForIdle()

        assertEquals(listOf(0), result.chosen)
    }
}
