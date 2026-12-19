@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.hosanna.composables.field

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.testing.hosannaPopup
import org.churchpresenter.hosanna.composables.testing.testIcon
import kotlin.test.Test

class MenuScreenshotTest {

    @Test
    fun items() = hosannaPopup("field/menu", "items", drive = {}) {
        Box(Modifier.size(320.dp, 320.dp)) {
            // The menu opens under whatever holds it, so it is held by a spot at the top.
            Box(Modifier.size(40.dp, 4.dp)) {
                Menu(expanded = true, onDismiss = {}) {
                    MenuHeader("Edit")
                    MenuItem("Cut", {}, leadingIcon = testIcon())
                    MenuItem("Copy", {}, selected = true)
                    MenuItem("Paste", {}, enabled = false)
                    MenuDivider()
                    MenuItem(
                        "Export",
                        {},
                        supporting = "A copy for the congregation, with no row times",
                        supportingLines = 3,
                    )
                }
            }
        }
    }
}
