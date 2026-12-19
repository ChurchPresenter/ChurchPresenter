@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.hosanna.composables.field

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.model.ComboBoxLabels
import org.churchpresenter.hosanna.composables.testing.hosannaComponent
import org.churchpresenter.hosanna.composables.testing.hosannaPopup
import org.churchpresenter.hosanna.composables.testing.testIcon
import kotlin.test.Test

class ComboBoxScreenshotTest {

    private val section = "field/combobox"
    private val labels = ComboBoxLabels("Clear", "Show list") { "Nothing matches $it" }
    private val languages = (1..12).map { "Language $it" }

    @Test
    fun rest() = hosannaComponent(section, "rest") {
        ComboBox(
            "All languages",
            languages,
            {},
            labels,
            Modifier.width(260.dp),
            label = "Language",
            leadingIcon = testIcon(),
            onClear = {},
        )
    }

    @Test
    fun open() = hosannaPopup(
        section,
        "open",
        drive = { onNodeWithContentDescription("Show list").performClick() },
    ) {
        Box(Modifier.size(300.dp, 420.dp)) {
            ComboBox("Language 2", languages, {}, labels, Modifier.width(260.dp))
        }
    }
}
