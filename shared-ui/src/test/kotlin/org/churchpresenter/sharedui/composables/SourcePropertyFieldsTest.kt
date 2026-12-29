package org.churchpresenter.sharedui.composables

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SourcePropertyFieldsTest {

    private fun ComposeUiTest.input(index: Int = 0): SemanticsNodeInteraction =
        onAllNodes(hasSetTextAction())[index]

    @Test
    fun `a text field reports every edit as it is typed`() = runComposeUiTest {
        var name by mutableStateOf("Title")
        setContent { PropertyTextField("Name", name) { name = it } }
        input().performTextReplacement("Welcome")
        waitForIdle()
        assertEquals("Welcome", name)
    }

    @Test
    fun `a commit field reports nothing while typing and the trimmed text on Done`() = runComposeUiTest {
        val commits = mutableListOf<String>()
        setContent { PropertyCommitTextField("Host", "10.0.0.1") { commits += it } }
        input().performTextReplacement(" 10.0.0.2 ")
        waitForIdle()
        assertEquals(emptyList(), commits)
        input().performImeAction()
        waitForIdle()
        assertEquals(listOf("10.0.0.2"), commits)
    }

    @Test
    fun `a commit field that was not changed commits nothing on Done`() = runComposeUiTest {
        val commits = mutableListOf<String>()
        setContent { PropertyCommitTextField("Host", "10.0.0.1") { commits += it } }
        input().performImeAction()
        waitForIdle()
        assertEquals(emptyList(), commits)
    }

    @Test
    fun `a commit field commits when focus leaves it`() = runComposeUiTest {
        val commits = mutableListOf<String>()
        setContent {
            Column {
                PropertyCommitTextField("Host", "10.0.0.1") { commits += it }
                PropertyTextField("Other", "") {}
            }
        }
        input(0).requestFocus()
        input(0).performTextReplacement("server.local")
        input(1).requestFocus()
        waitForIdle()
        assertEquals(listOf("server.local"), commits)
    }

    @Test
    fun `a commit field that loses focus unchanged commits nothing`() = runComposeUiTest {
        val commits = mutableListOf<String>()
        setContent {
            Column {
                PropertyCommitTextField("Host", "10.0.0.1") { commits += it }
                PropertyTextField("Other", "") {}
            }
        }
        input(0).requestFocus()
        input(1).requestFocus()
        waitForIdle()
        assertEquals(emptyList(), commits)
    }
}
