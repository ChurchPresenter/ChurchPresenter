@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.announcements

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Finding the announcement's copy of a button both halves of the tab have: the one above, even when
 * the timer's has no bounds -- as it can have on a slow machine before it is laid out, which the
 * lookup used to take for the topmost.
 */
class AnnouncementsTabFindersTest {

    @Composable
    private fun Button(label: String, size: Int, clicked: MutableList<String>, tag: String) {
        Box(
            Modifier.size(size.dp).clickable { clicked += tag }.semantics { contentDescription = label },
        )
    }

    @Test
    fun `the announcement's button is the placed one above, not a timer button with no bounds`() = runComposeUiTest {
        val clicked = mutableListOf<String>()
        setContent {
            Column {
                // The timer's, listed first and with no size, so no bounds
                Button("Add to Schedule", 0, clicked, "timer")
                Spacer(Modifier.height(10.dp))
                Button("Add to Schedule", 40, clicked, "announcement")
            }
        }
        waitForIdle()

        annButton("Add to Schedule").performClick()

        assertEquals(listOf("announcement"), clicked)
    }

    @Test
    fun `with both placed the upper one is the announcement's and the lower one the timer's`() = runComposeUiTest {
        val clicked = mutableListOf<String>()
        setContent {
            Column {
                Button("Add to Schedule", 40, clicked, "announcement")
                Spacer(Modifier.height(10.dp))
                Button("Add to Schedule", 40, clicked, "timer")
            }
        }
        waitForIdle()

        annButton("Add to Schedule").performClick()
        timerButton("Add to Schedule").performClick()

        assertEquals(listOf("announcement", "timer"), clicked)
    }
}
