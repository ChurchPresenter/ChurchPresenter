@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.sharedui.composables

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test

class SourcePropertyFieldsRecomposeTest {

    @Test
    fun `fields handed new values and labels show them`() = runComposeUiTest {
        var generation by mutableIntStateOf(0)
        var modifier by mutableStateOf<Modifier>(Modifier)
        setContent {
            val gen = generation
            MaterialTheme {
                Column {
                    PropertyTextField("Name $gen", "text$gen", modifier) { gen }
                    PropertyCommitTextField("Commit $gen", "commit$gen", modifier) { gen }
                }
            }
        }
        repeat(3) {
            generation++
            modifier = Modifier
            waitForIdle()
        }
        onNodeWithText("text3").assertExists()
        onNodeWithText("commit3").assertExists()
    }
}
