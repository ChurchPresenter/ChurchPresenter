@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.hosanna.composables.surface

import androidx.compose.ui.test.ExperimentalTestApi
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.testing.hosannaPopup
import org.churchpresenter.hosanna.composables.testing.testIcon
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.text.Text
import kotlin.test.Test

class AlertDialogScreenshotTest {

    private val section = "surface/alertDialog"

    @Test
    fun question() = hosannaPopup(section, "question", drive = {}) {
        AlertDialog(
            onDismissRequest = {},
            confirmButton = { StandardButton("Delete", {}, hierarchy = ButtonHierarchy.Tertiary) },
            dismissButton = { StandardButton("Cancel", {}, hierarchy = ButtonHierarchy.Tertiary) },
            title = { Text("Delete the song?") },
            text = { Text("It is removed from the song book and cannot be brought back.") },
        )
    }

    @Test
    fun withIcon() = hosannaPopup(section, "with_icon", drive = {}) {
        AlertDialog(
            onDismissRequest = {},
            confirmButton = { StandardButton("OK", {}) },
            icon = { Icon(testIcon(), null) },
            title = { Text("Screen found") },
            text = { Text("A new screen was plugged in.") },
        )
    }
}
