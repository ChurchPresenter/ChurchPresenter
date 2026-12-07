@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.macros

import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.text.Text
import kotlin.test.Test
import kotlin.test.assertEquals

class SmallKeyTest {

    @Test
    fun `a key with a description is named by it and takes the width it is given`() = runComposeUiTest {
        var clicks = 0
        setContent {
            MaterialTheme {
                SmallKey(onClick = { clicks++ }, modifier = Modifier.width(48.dp), description = "Open") {
                    Text("x")
                }
            }
        }
        onNodeWithContentDescription("Open").assertWidthIsEqualTo(48.dp).performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun `a key without a description is read by its label`() = runComposeUiTest {
        var clicks = 0
        setContent { MaterialTheme { SmallKey(onClick = { clicks++ }) { Text("Go") } } }
        onNodeWithText("Go").performClick()
        assertEquals(1, clicks)
    }
}
