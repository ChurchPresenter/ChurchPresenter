package org.churchpresenter.hosanna.composables.navigation

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.testing.hosannaComponent
import org.churchpresenter.hosanna.composables.text.Text
import kotlin.test.Test

class TabRowScreenshotTest {

    @Test
    fun tabRow() = hosannaComponent("navigation/tabRow", "second_open") {
        TabRow(listOf("Songs (13)", "Bible (6)", "Activity"), 1, {}, Modifier.width(420.dp))
    }

    @Test
    fun strip() = hosannaComponent("navigation/scrollableTabStrip", "with_line") {
        ScrollableTabStrip(ScrollState(0), Modifier.width(300.dp), divider = true) {
            listOf("System", "Bible", "Background", "Profiles").forEachIndexed { index, name ->
                ScrollTab(index == 0, {}) { Text(name, Modifier.padding(horizontal = 9.dp)) }
            }
        }
    }
}
