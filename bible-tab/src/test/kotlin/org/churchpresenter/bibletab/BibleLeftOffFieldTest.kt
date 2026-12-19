@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.bibletab

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import org.churchpresenter.settings.AppSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BibleLeftOffFieldTest {

    private class Harness {
        var text by mutableStateOf("")
        var shown by mutableStateOf(true)
        val saved = mutableListOf<String>()
        var focused = false
        var done = 0
    }

    private fun field(initial: String = "", block: ComposeUiTest.(Harness) -> Unit) {
        val harness = Harness().apply { text = initial }
        runComposeUiTest {
            setContent {
                MaterialTheme {
                    if (harness.shown) {
                        BibleLeftOffField(
                            BibleLeftOffNote(
                                text = harness.text,
                                onSave = {
                                    harness.saved += it
                                    harness.text = it
                                },
                                onFocusChanged = { harness.focused = it },
                                onDone = { harness.done++ },
                            ),
                        )
                    }
                }
            }
            block(harness)
        }
    }

    private fun ComposeUiTest.input() =
        onNode(
            hasSetTextAction() and
                (hasTestTag(BIBLE_LEFT_OFF_TAG) or hasAnyAncestor(hasTestTag(BIBLE_LEFT_OFF_TAG))),
        )

    @Test
    fun `the saved note is shown`() = field("Romans 8:17") {
        input().assertTextContains("Romans 8:17")
    }

    @Test
    fun `typing is saved once it pauses, not on every letter`() = field { harness ->
        mainClock.autoAdvance = false
        input().performTextInput("Romans")
        mainClock.advanceTimeByFrame()
        assertTrue(harness.saved.isEmpty(), harness.saved.toString())

        mainClock.advanceTimeBy(1_000, ignoreFrameDuration = true)
        mainClock.advanceTimeByFrame()

        assertEquals(listOf("Romans"), harness.saved)
    }

    @Test
    fun `Enter saves at once and ends the typing`() = field("Romans 8") { harness ->
        mainClock.autoAdvance = false
        input().performClick()
        input().performTextReplacement("Romans 9")
        mainClock.advanceTimeByFrame()
        input().performKeyInput { pressKey(Key.Enter) }
        mainClock.advanceTimeByFrame()

        assertEquals(listOf("Romans 9"), harness.saved)
        assertEquals(1, harness.done)
    }

    @Test
    fun `leaving the screen keeps what was typed and gives the keys back`() = field { harness ->
        mainClock.autoAdvance = false
        input().performClick()
        input().performTextInput("John 3")
        mainClock.advanceTimeByFrame()
        assertTrue(harness.focused)

        harness.shown = false
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()

        assertEquals(listOf("John 3"), harness.saved)
        assertEquals(false, harness.focused)
    }

    @Test
    fun `nothing is saved when nothing changed`() = field("Romans 8") { harness ->
        input().performClick()
        waitForIdle()
        input().performKeyInput { pressKey(Key.Enter) }
        waitForIdle()

        assertTrue(harness.saved.isEmpty(), harness.saved.toString())
    }

    private fun shownNote(text: String = ""): (AppSettings) -> AppSettings =
        { it.copy(bibleSettings = it.bibleSettings.copy(showLeftOffNote = true, leftOffNote = text)) }

    @Test
    fun `the tab shows no note until the setting asks for it`() = bibleTab { _, _ ->
        onNodeWithTag(BIBLE_LEFT_OFF_TAG).assertDoesNotExist()
    }

    @Test
    fun `typing in the note never moves through the verses`() = bibleTab(settings = shownNote()) { vm, _ ->
        input().performClick()
        input().performTextInput("Romans 8")
        input().performKeyInput {
            pressKey(Key.DirectionDown)
            pressKey(Key.DirectionDown)
            pressKey(Key.Spacebar)
        }
        waitForIdle()

        assertEquals(0, vm.selectedVerseIndex.value)
    }

    @Test
    fun `the note stays when another book is opened`() = bibleTab(settings = shownNote("Romans 8:17")) { vm, _ ->
        vm.selectBook(2)
        waitForIdle()

        input().assertTextContains("Romans 8:17")
    }
}
