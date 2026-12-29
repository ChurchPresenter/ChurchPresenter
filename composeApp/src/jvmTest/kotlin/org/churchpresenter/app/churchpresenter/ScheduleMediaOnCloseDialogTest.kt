@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.app.churchpresenter

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** What the app asks as it closes with media outside the library: copy it in, skip, or stay. */
class ScheduleMediaOnCloseDialogTest {

    private class Answers {
        var copy = 0
        var skip = 0
        var cancel = 0
    }

    private fun dialog(count: Int = 3, block: ComposeUiTest.(Answers) -> Unit) =
        runComposeUiTest {
            val answers = Answers()
            setContent {
                MaterialTheme {
                    ScheduleMediaOnCloseDialog(
                        count = count,
                        onCopyAndClose = { answers.copy++ },
                        onCloseWithoutCopying = { answers.skip++ },
                        onCancel = { answers.cancel++ },
                    )
                }
            }
            block(answers)
        }

    @Test
    fun `it names how many files the schedule plays from outside`() = dialog(count = 3) { _ ->
        onNodeWithText("Copy the schedule's media?").assertExists()
        onNodeWithText("(3)", substring = true).assertExists()
    }

    @Test
    fun `Copy and close asks for the copy once and shows that it is working`() = dialog { answers ->
        onNodeWithText("Copy and close").performClick()
        waitForIdle()
        assertEquals(1, answers.copy)
        onNodeWithText("Copying…").assertExists()
        onNodeWithText("Cancel").assertIsNotEnabled()
        onNodeWithText("Close without copying").assertIsNotEnabled()
    }

    @Test
    fun `Close without copying leaves the files where they are`() = dialog { answers ->
        onNodeWithText("Close without copying").performClick()
        assertEquals(1, answers.skip)
        assertEquals(0, answers.copy)
    }

    @Test
    fun `Cancel stays open`() = dialog { answers ->
        onNodeWithText("Cancel").performClick()
        assertEquals(1, answers.cancel)
        assertEquals(0, answers.skip)
    }
}
